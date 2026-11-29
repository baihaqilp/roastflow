#!/usr/bin/env bash
# Encrypts the newest backup with gpg and copies it to a folder outside this PC (external disk, synced cloud folder).
set -euo pipefail

DEST="${1:?usage: offsite-copy.sh <destination-folder> [file.dump]}"
BACKUP_DIR="${BACKUP_DIR:-$(dirname "$0")/../backups}"
PASSPHRASE_FILE="${ROASTFLOW_BACKUP_PASSPHRASE_FILE:?set ROASTFLOW_BACKUP_PASSPHRASE_FILE to a file holding the passphrase}"
KEEP="${OFFSITE_KEEP:-8}"

# A missing folder usually means the disk is not plugged in; creating it would leave the copy on this PC.
[ -d "$DEST" ] || { echo "Destination $DEST does not exist (disk not mounted?)" >&2; exit 1; }
[ -s "$PASSPHRASE_FILE" ] || { echo "Passphrase file $PASSPHRASE_FILE is missing or empty" >&2; exit 1; }

DUMP="${2:-$(ls -1t "$BACKUP_DIR"/*.dump 2>/dev/null | head -n 1 || true)}"
[ -n "$DUMP" ] && [ -f "$DUMP" ] || { echo "No backup found in $BACKUP_DIR" >&2; exit 1; }
(cd "$(dirname "$DUMP")" && sha256sum --check --quiet "$(basename "$DUMP").sha256")

NAME="$(basename "$DUMP").gpg"
PARTIAL="$DEST/$NAME.partial"
# Any exit before the final rename removes the half-written copy from the destination.
trap 'rm -f -- "$PARTIAL"' EXIT
GPG=(gpg --batch --yes --quiet --pinentry-mode loopback --passphrase-file "$PASSPHRASE_FILE" --no-symkey-cache)
"${GPG[@]}" --symmetric --cipher-algo AES256 --output "$PARTIAL" "$DUMP"

# Decrypting the copy that landed on the destination proves it is readable, not just written.
ORIGINAL_SHA="$(cut -d' ' -f1 "$DUMP.sha256")"
COPY_SHA="$( ("${GPG[@]}" --decrypt "$PARTIAL" || echo unreadable) | sha256sum | cut -d' ' -f1)"
if [ "$COPY_SHA" != "$ORIGINAL_SHA" ]; then
    echo "Encrypted copy does not decrypt to the original backup" >&2
    exit 1
fi
mv "$PARTIAL" "$DEST/$NAME"
cp "$DUMP.sha256" "$DEST/$(basename "$DUMP").sha256"

# Retention only touches encrypted RoastFlow dumps in the destination folder.
ls -1t "$DEST"/*.dump.gpg 2>/dev/null | tail -n +"$((KEEP + 1))" | while read -r old; do
    rm -f -- "$old" "${old%.gpg}.sha256"
done

echo "Offsite copy verified: $DEST/$NAME"
