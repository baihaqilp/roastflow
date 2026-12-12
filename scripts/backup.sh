#!/usr/bin/env bash
# Read-only on the database: writes a pg_dump custom-format file and its SHA-256 next to it.
set -euo pipefail

export PGHOST="${PGHOST:-localhost}"
export PGPORT="${PGPORT:-5432}"
export PGUSER="${PGUSER:-postgres}"
export PGPASSWORD="${PGPASSWORD:-${DB_PASSWORD:-postgres}}"
DATABASE="${PGDATABASE:-roastflow}"
BACKUP_DIR="${BACKUP_DIR:-$(dirname "$0")/../backups}"
KEEP="${KEEP:-14}"

mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
TARGET="$BACKUP_DIR/$DATABASE-$STAMP.dump"

# Write to a temp name first so a failed or interrupted dump never looks like a valid backup; never leave it behind.
trap 'rm -f -- "$TARGET.partial"' EXIT
pg_dump --format=custom --no-owner --no-privileges --dbname="$DATABASE" --file="$TARGET.partial"
mv "$TARGET.partial" "$TARGET"
(cd "$BACKUP_DIR" && sha256sum "$(basename "$TARGET")" > "$(basename "$TARGET").sha256")

# Retention only touches this database's dump files in the backup directory.
ls -1t "$BACKUP_DIR/$DATABASE"-*.dump 2>/dev/null | tail -n +"$((KEEP + 1))" | while read -r old; do
    rm -f -- "$old" "$old.sha256"
done

echo "Backup written: $TARGET ($(du -h "$TARGET" | cut -f1))"
