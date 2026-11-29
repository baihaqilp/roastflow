#!/usr/bin/env bash
# Nightly job: local backup, then the encrypted offsite copy when OFFSITE_DIR is set; any failure sends an alert.
set -euo pipefail

SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
ALERT="${ALERT_COMMAND:-$SCRIPTS/notify.sh}"
trap 'status=$?; [ $status -eq 0 ] || "$ALERT" "Nightly backup failed (exit $status); see journalctl --user -u roastflow-backup"' EXIT

"$SCRIPTS/backup.sh"
if [ -n "${OFFSITE_DIR:-}" ]; then
    "$SCRIPTS/offsite-copy.sh" "$OFFSITE_DIR"
fi
