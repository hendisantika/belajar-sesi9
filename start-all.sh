#!/usr/bin/env bash
# Jalankan semua service lab Sesi 9 di background, sesuai urutan:
#   PostgreSQL (docker compose) -> config-server -> eureka-server -> auth/journal/report -> gateway
#
#   ./start-all.sh                        # build otomatis bila jar belum ada
#   ./start-all.sh --build                # build ulang dulu (tanpa test)
#   POSTGRES_PORT=55432 ./start-all.sh    # bila port 5432 sudah dipakai PostgreSQL lokal
#
# Log & PID setiap service: logs/<service>.log, logs/<service>.pid
# Hentikan dengan: ./stop-all.sh   (tambahkan --db untuk mematikan PostgreSQL juga)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
LOG_DIR="$ROOT/logs"
export POSTGRES_PORT="${POSTGRES_PORT:-5432}"
export DB_PORT="${DB_PORT:-$POSTGRES_PORT}"
TIMEOUT="${START_TIMEOUT:-180}"

INFRA="config-server:8888 eureka-server:8761"
BUSINESS="auth-service:8081 journal-service:8082 report-service:8083"
EDGE="gateway:8080"

info() { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
ok()   { printf '\033[1;32m ✔\033[0m %s\n' "$*"; }
fail() { printf '\033[1;31m ✘\033[0m %s\n' "$*" >&2; exit 1; }

port_in_use() { lsof -iTCP:"$1" -sTCP:LISTEN -P >/dev/null 2>&1; }

# 0. Pastikan tidak ada service yang sudah jalan di port yang sama
for s in $INFRA $BUSINESS $EDGE; do
  port_in_use "${s##*:}" && fail "Port ${s##*:} (${s%%:*}) sudah dipakai. Jalankan ./stop-all.sh dulu."
done

# 1. Build
mkdir -p "$LOG_DIR"
need_build=false
[ "${1:-}" = "--build" ] && need_build=true
for s in $INFRA $BUSINESS $EDGE; do
  n="${s%%:*}"
  ls "$ROOT/$n"/target/"$n"-*.jar >/dev/null 2>&1 || need_build=true
done
if $need_build; then
  info "Build semua module (tanpa test)..."
  (cd "$ROOT" && ./mvnw -q -DskipTests package) || fail "Build gagal"
  ok "Build selesai"
fi

# 2. PostgreSQL
if [ -z "$(docker ps -q --filter name=^autochem-postgres-sesi9$ --filter status=running)" ]; then
  port_in_use "$POSTGRES_PORT" && fail "Port $POSTGRES_PORT sudah dipakai proses lain. Coba: POSTGRES_PORT=55432 ./start-all.sh"
  info "Start PostgreSQL di port $POSTGRES_PORT..."
  (cd "$ROOT" && docker compose up -d --wait >/dev/null 2>&1) || fail "PostgreSQL gagal start (cek: docker compose logs postgres)"
fi
ok "PostgreSQL siap (DB_PORT=$DB_PORT)"

# 3. Service Spring Boot
start() {
  local n="$1" jar
  jar="$(ls "$ROOT/$n"/target/"$n"-*.jar | head -1)"
  # dijalankan dari folder service: config-server membaca ../config-repo secara relatif.
  # exec: subshell digantikan java, sehingga $! = PID java dan tidak ada proses bash yang memegang stdout
  (cd "$ROOT/$n" && exec nohup java -jar "$jar" </dev/null >"$LOG_DIR/$n.log" 2>&1) &
  echo $! >"$LOG_DIR/$n.pid"
}

wait_up() {
  local n="$1" p="$2" i=0
  until curl -sf "http://localhost:$p/actuator/health" >/dev/null; do
    if ! kill -0 "$(cat "$LOG_DIR/$n.pid")" 2>/dev/null || [ "$i" -ge "$TIMEOUT" ]; then
      tail -30 "$LOG_DIR/$n.log" >&2
      fail "$n gagal start (log: logs/$n.log)"
    fi
    sleep 2; i=$((i + 2))
  done
  ok "$n UP di :$p"
}

start_group() {
  local s
  for s in "$@"; do info "Start ${s%%:*}..."; start "${s%%:*}"; done
  for s in "$@"; do wait_up "${s%%:*}" "${s##*:}"; done
}

start_group $INFRA
start_group $BUSINESS
start_group $EDGE

# 4. Tunggu gateway bisa me-routing (cache registry Eureka ±30–60 detik).
#    Probe lewat route kontrak OpenAPI (/<service>/openapi.yml) yang TIDAK memakai circuit breaker.
#    Jangan probe lewat route bisnis (mis. /api/v1/accounts): 503 "Unable to find instance" saat registry
#    belum siap ikut dihitung sebagai kegagalan dan bisa membuat journalCB/reportCB OPEN sebelum dipakai.
info "Menunggu gateway mendapatkan registry dari Eureka..."
for svc in auth-service journal-service report-service; do
  i=0
  until [ "$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:8080/$svc/openapi.yml")" = 200 ]; do
    [ "$i" -ge "$TIMEOUT" ] && fail "Gateway belum bisa me-routing ke $svc setelah ${TIMEOUT} detik"
    sleep 3; i=$((i + 3))
  done
done
ok "Gateway siap me-routing"

# 5. Tunggu report-service bisa memanggil journal-service (OpenFeign via Eureka)
info "Menunggu report-service menemukan journal-service..."
i=0
until curl -s 'http://localhost:8083/api/v1/reports/trial-balance?asOf=2026-11-30' | grep -q '"source":"LIVE"'; do
  [ "$i" -ge "$TIMEOUT" ] && fail "report-service belum bisa memanggil journal-service setelah ${TIMEOUT} detik"
  sleep 5; i=$((i + 5))
done
ok "report-service -> journal-service siap"

cat <<EOF

Semua service berjalan:
  gateway         http://localhost:8080
  config-server   http://localhost:8888
  eureka          http://localhost:8761
  auth-service    http://localhost:8081
  journal-service http://localhost:8082
  report-service  http://localhost:8083

Coba:
  curl -u budi:secret http://localhost:8080/api/v1/auth/me
  curl -i "http://localhost:8080/api/v1/reports/trial-balance?asOf=2026-11-30"   # lihat X-Correlation-Id
  curl http://localhost:8080/actuator/circuitbreakers
  ./scenario-test.sh                       # Step 10: uji correlation ID, idempotency & kegagalan terarah

Log: logs/<service>.log   |   Stop: ./stop-all.sh [--db]
EOF
