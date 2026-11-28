#!/usr/bin/env bash
# Restores into a NEW database only; switching the application to it is a deliberate manual step (docs/OPERATIONS.md).
set -euo pipefail

DUMP="${1:?usage: restore.sh <file.dump> <new_database_name>}"
TARGET="${2:?usage: restore.sh <file.dump> <new_database_name>}"

export PGHOST="${PGHOST:-localhost}"
export PGPORT="${PGPORT:-5432}"
export PGUSER="${PGUSER:-postgres}"
export PGPASSWORD="${PGPASSWORD:-${DB_PASSWORD:-postgres}}"

(cd "$(dirname "$DUMP")" && sha256sum --check --quiet "$(basename "$DUMP").sha256")

if psql --dbname=postgres -At -c "select 1 from pg_database where datname = '$TARGET'" | grep -q 1; then
    echo "Database '$TARGET' already exists; refusing to overwrite it. Choose a new name." >&2
    exit 1
fi

createdb "$TARGET"
pg_restore --dbname="$TARGET" --no-owner --exit-on-error "$DUMP"
echo "Restored $DUMP into new database '$TARGET'."
