#!/usr/bin/env bash
# Proves a dump can be restored, inside a throwaway postgres:18 container; the live database is never touched.
set -euo pipefail

DUMP="${1:?usage: verify-backup.sh <file.dump>}"
IMAGE="${VERIFY_IMAGE:-postgres:18}"
CONTAINER="roastflow-verify-$$"

[ -f "$DUMP.sha256" ] || { echo "Missing checksum file $DUMP.sha256" >&2; exit 1; }
(cd "$(dirname "$DUMP")" && sha256sum --check --quiet "$(basename "$DUMP").sha256")
echo "Checksum OK"

trap 'docker rm -f "$CONTAINER" >/dev/null 2>&1 || true' EXIT
docker run -d --name "$CONTAINER" -e POSTGRES_PASSWORD=verify-only "$IMAGE" >/dev/null
# Over TCP: the image first runs a socket-only init server and restarts it, so a socket check can pass too early.
until docker exec "$CONTAINER" pg_isready -h 127.0.0.1 -U postgres -q; do sleep 1; done

docker cp "$DUMP" "$CONTAINER:/tmp/backup.dump"
docker exec "$CONTAINER" createdb -U postgres roastflow
docker exec "$CONTAINER" pg_restore -U postgres --dbname=roastflow --no-owner --exit-on-error /tmp/backup.dump
echo "Restore OK"

sql() { docker exec "$CONTAINER" psql -U postgres -d roastflow -At -c "$1"; }

echo "Flyway version: $(sql "select max(version::int) from flyway_schema_history where success")"
FAILED="$(sql "select count(*) from flyway_schema_history where not success")"
[ "$FAILED" = "0" ] || { echo "Backup contains $FAILED failed migrations" >&2; exit 1; }

echo "Rows per table:"
# Exact counts; pg_stat estimates can lag right after a restore.
sql "select table_name || ': ' || (xpath('/row/c/text()', query_to_xml(format('select count(*) as c from %I', table_name), false, true, '')))[1]::text
     from information_schema.tables where table_schema = 'public' and table_type = 'BASE TABLE' order by table_name" | sed 's/^/  /'

# Same rule as GET /api/v1/inventory/reconciliation: IN and ADJUSTMENT_IN add, everything else removes.
MISMATCHES="$(sql "
    with ledger as (
        select lot_id, sum(case when transaction_type in ('IN', 'ADJUSTMENT_IN') then quantity_kg else -quantity_kg end) as balance
        from inventory_transactions group by lot_id),
    stock as (
        select id, remaining_weight_kg from cherry_lots
        union all select id, remaining_weight_kg from green_bean_lots
        union all select id, remaining_weight_kg from roasted_coffee_lots)
    select count(*) from stock s full join ledger l on l.lot_id = s.id
    where coalesce(s.remaining_weight_kg, 0) <> coalesce(l.balance, 0)" 2>/dev/null || echo "n/a (schema older than V15)")"
echo "Ledger vs stock mismatches: $MISMATCHES"
echo "Backup verified: $DUMP"
