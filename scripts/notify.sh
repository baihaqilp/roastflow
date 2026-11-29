#!/usr/bin/env bash
# Sends one alert line to Telegram when TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID are set; otherwise only logs it.
set -euo pipefail

MESSAGE="${1:?usage: notify.sh <message>}"
TEXT="[RoastFlow $(hostname)] $MESSAGE"
echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) ALERT $MESSAGE" >&2

if [ -z "${TELEGRAM_BOT_TOKEN:-}" ] || [ -z "${TELEGRAM_CHAT_ID:-}" ]; then
    echo "Telegram not configured; alert logged only" >&2
    exit 0
fi

API="${TELEGRAM_API_BASE:-https://api.telegram.org}"
# The token travels in a curl config on stdin, so it never appears in the process list or in logs.
if ! printf 'url = "%s/bot%s/sendMessage"\n' "$API" "$TELEGRAM_BOT_TOKEN" | curl --silent --show-error --fail \
        --max-time 15 --config - \
        --data-urlencode "chat_id=$TELEGRAM_CHAT_ID" --data-urlencode "text=$TEXT" --output /dev/null; then
    echo "Telegram delivery failed" >&2
    exit 1
fi
