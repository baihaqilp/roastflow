#!/usr/bin/env bash
# Checks the app, backup freshness and disk space; alerts only when the overall state changes, not on every run.
set -uo pipefail

SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
HEALTH_URL="${ROASTFLOW_HEALTH_URL:-http://localhost:8080/actuator/health}"
BACKUP_DIR="${BACKUP_DIR:-$SCRIPTS/../backups}"
OFFSITE_DIR="${OFFSITE_DIR:-}"
MAX_BACKUP_AGE_HOURS="${MAX_BACKUP_AGE_HOURS:-26}"
MAX_OFFSITE_AGE_HOURS="${MAX_OFFSITE_AGE_HOURS:-192}"
MAX_DISK_PERCENT="${MAX_DISK_PERCENT:-90}"
STATE_FILE="${HEALTH_STATE_FILE:-${XDG_STATE_HOME:-$HOME/.local/state}/roastflow/health.state}"
ALERT="${ALERT_COMMAND:-$SCRIPTS/notify.sh}"

# Keys decide whether the state changed; details (ages, percentages) only go into the message.
keys=()
problems=()
fail() { keys+=("$1"); problems+=("$2"); }

CURL=(curl --silent --max-time 10)
[ -n "${HEALTH_CA_CERT:-}" ] && CURL+=(--cacert "$HEALTH_CA_CERT")
if ! "${CURL[@]}" "$HEALTH_URL" | grep -q '"status":"UP"'; then
    fail app-down "app not UP at $HEALTH_URL"
fi

newest_age_hours() {
    local newest
    newest="$(find "$1" -maxdepth 1 -type f -name "$2" -printf '%T@\n' 2>/dev/null | sort -n | tail -n 1)"
    [ -n "$newest" ] || { echo none; return; }
    echo $(( ($(date +%s) - ${newest%.*}) / 3600 ))
}

age="$(newest_age_hours "$BACKUP_DIR" "*.dump")"
if [ "$age" = none ]; then
    fail backup-missing "no local backup in $BACKUP_DIR"
elif [ "$age" -gt "$MAX_BACKUP_AGE_HOURS" ]; then
    fail backup-stale "newest local backup is ${age}h old"
fi

if [ -n "$OFFSITE_DIR" ]; then
    if [ ! -d "$OFFSITE_DIR" ]; then
        fail offsite-unavailable "offsite folder $OFFSITE_DIR not available"
    else
        age="$(newest_age_hours "$OFFSITE_DIR" "*.dump.gpg")"
        if [ "$age" = none ]; then
            fail offsite-missing "no offsite copy in $OFFSITE_DIR"
        elif [ "$age" -gt "$MAX_OFFSITE_AGE_HOURS" ]; then
            fail offsite-stale "newest offsite copy is ${age}h old"
        fi
    fi
fi

disk="$(df --output=pcent "$BACKUP_DIR" 2>/dev/null | tail -n 1 | tr -dc '0-9')"
if [ -n "$disk" ] && [ "$disk" -ge "$MAX_DISK_PERCENT" ]; then
    fail disk-full "disk ${disk}% full"
fi

mkdir -p "$(dirname "$STATE_FILE")"
previous="$(cat "$STATE_FILE" 2>/dev/null || echo OK)"
current="${keys[*]:-OK}"
if [ "$current" = OK ]; then
    echo OK
else
    details="$(printf '%s; ' "${problems[@]}")"
    echo "FAIL: ${details%; }"
fi

if [ "$current" != "$previous" ]; then
    if [ "$current" = OK ]; then
        "$ALERT" "Recovered: all checks pass"
    else
        "$ALERT" "FAIL: ${details%; }"
    fi
fi
echo "$current" > "$STATE_FILE"

[ "$current" = OK ]
