#!/usr/bin/env bash
# Hentikan semua service lab Sesi 9 (urutan kebalikan dari start-all.sh).
#
#   ./stop-all.sh         # hentikan service Spring Boot, PostgreSQL tetap jalan
#   ./stop-all.sh --db    # sekaligus matikan container PostgreSQL (data di volume tetap aman)
set -uo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
LOG_DIR="$ROOT/logs"
SERVICES="gateway report-service journal-service auth-service eureka-server config-server"

ok() { printf '\033[1;32m ✔\033[0m %s\n' "$*"; }

for n in $SERVICES; do
  # PID dari start-all.sh, plus proses yang dijalankan manual (java -jar target/<service>-x.jar)
  pids="$(cat "$LOG_DIR/$n.pid" 2>/dev/null; pgrep -f "target/$n-[0-9].*\.jar" || true)"
  pids="$(echo "$pids" | sort -u | while read -r p; do [ -n "$p" ] && kill -0 "$p" 2>/dev/null && echo "$p"; done)"
  rm -f "$LOG_DIR/$n.pid"
  if [ -z "$pids" ]; then
    echo "  - $n tidak berjalan"
    continue
  fi
  kill $pids 2>/dev/null
  i=0
  while kill -0 $pids 2>/dev/null && [ "$i" -lt 30 ]; do sleep 1; i=$((i + 1)); done
  kill -0 $pids 2>/dev/null && kill -9 $pids 2>/dev/null
  ok "$n dihentikan"
done

if [ "${1:-}" = "--db" ]; then
  (cd "$ROOT" && docker compose down >/dev/null 2>&1) && ok "PostgreSQL dihentikan (volume tetap ada)"
fi
