#!/usr/bin/env bash
# Step 10 Sesi 9: uji end-to-end lewat gateway, hasilnya ditulis ke docs/sesi9-test-result.md
#   1. Correlation ID: satu ID terlihat di respons & log gateway, report-service, journal-service
#   2. Idempotency: posting yang sama dua kali (Idempotency-Key sama) -> respons sama, GL tetap satu mutasi
#   3. HTTP client: report-service -> journal-service (OpenFeign & HTTP Service Client)
#   4. Kegagalan terarah: journal-service mati -> snapshot / 503; report-service mati -> fallback 503 gateway
#   5. Status circuit breaker (actuator gateway & report-service)
# Prasyarat: ./start-all.sh sudah berjalan. Service yang dimatikan akan dinyalakan lagi di akhir.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
GW="${GATEWAY_URL:-http://localhost:8080}"
OUT="$ROOT/docs/sesi9-test-result.md"
LOG_DIR="$ROOT/logs"
TODAY="$(TZ=Asia/Jakarta date +%F)"
# service yang dinyalakan ulang harus memakai port PostgreSQL yang sama dengan start-all.sh
export DB_PORT="${DB_PORT:-$(docker port autochem-postgres-sesi9 5432 2>/dev/null | head -1 | awk -F: '{print $NF}')}"
export DB_PORT="${DB_PORT:-5432}"
RUN_ID="$(date +%H%M%S)"
CID="demo-sesi9-$RUN_ID"
PASS=0; FAIL=0
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT

command -v jq >/dev/null || { echo "butuh jq"; exit 1; }
curl -sf "$GW/actuator/health" >/dev/null || { echo "gateway belum jalan, jalankan ./start-all.sh"; exit 1; }

md()    { printf '%s\n' "$*" >>"$OUT"; }
code()  { md '```'"${2:-}"; printf '%s\n' "$1" >>"$OUT"; md '```'; }
check() { # check "deskripsi" kondisi(0/1)
  if [ "$2" = 0 ]; then PASS=$((PASS + 1)); md "- ✅ $1"; printf ' \033[1;32m✔\033[0m %s\n' "$1"
  else FAIL=$((FAIL + 1)); md "- ❌ $1"; printf ' \033[1;31m✘\033[0m %s\n' "$1"; fi
}
is() { [ "$1" = "$2" ] && echo 0 || echo 1; }
stop_service() {
  local n="$1" pid
  pid="$(cat "$LOG_DIR/$n.pid" 2>/dev/null)"
  [ -n "$pid" ] && kill "$pid" 2>/dev/null
  while [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; do sleep 1; done
}
start_service() {
  local n="$1" p="$2" jar
  jar="$(ls "$ROOT/$n"/target/"$n"-*.jar | head -1)"
  (cd "$ROOT/$n" && exec nohup java -jar "$jar" </dev/null >>"$LOG_DIR/$n.log" 2>&1) &
  echo $! >"$LOG_DIR/$n.pid"
  until curl -sf "http://localhost:$p/actuator/health" >/dev/null; do
    kill -0 "$(cat "$LOG_DIR/$n.pid")" 2>/dev/null || { echo "$n gagal start (log: logs/$n.log)"; exit 1; }
    sleep 2
  done
}

# Pastikan gateway sudah menemukan journal-service & report-service di Eureka. Probe lewat route kontrak
# OpenAPI yang tidak memakai circuit breaker, supaya 503 saat registry belum siap tidak membuat journalCB/reportCB OPEN.
for svc in journal-service report-service; do
  i=0
  until [ "$(curl -s -o /dev/null -w '%{http_code}' "$GW/$svc/openapi.yml")" = 200 ]; do
    [ "$i" -ge 120 ] && { echo "gateway belum menemukan $svc di Eureka"; exit 1; }
    sleep 3; i=$((i + 3))
  done
done

# Circuit breaker gateway yang masih OPEN (mis. sisa run sebelumnya, bagian 5) menolak semua request.
# Tunggu wait-duration-in-open-state (20s) agar request berikutnya masuk HALF_OPEN.
if curl -s "$GW/actuator/circuitbreakers" | jq -e '[.circuitBreakers[].state] | index("OPEN")' >/dev/null; then
  echo "Circuit breaker gateway masih OPEN, menunggu 21 detik..."
  sleep 21
fi

# Pastikan report-service sudah menemukan journal-service di Eureka sebelum mulai menguji
i=0
until curl -s "$GW/api/v1/reports/trial-balance?asOf=2026-11-30" | grep -q '"source":"LIVE"'; do
  [ "$i" -ge 120 ] && { echo "report-service belum bisa memanggil journal-service"; exit 1; }
  sleep 5; i=$((i + 5))
done

mkdir -p "$ROOT/docs"
cat >"$OUT" <<EOF
# Hasil Uji Sesi 9 — Gateway, OpenFeign, Resilience & Idempotency

Dijalankan: $(TZ=Asia/Jakarta date '+%d-%m-%Y %H:%M:%S %Z') lewat \`./scenario-test.sh\` terhadap stack lokal
(\`./start-all.sh\`: config-server, eureka, auth/journal/report-service, gateway, PostgreSQL).
Semua request lewat gateway \`$GW\`.

EOF

# ---------------------------------------------------------------- 1. Correlation ID
echo "==> 1. Correlation ID"
md "## 1. Correlation ID dari gateway sampai service terakhir"
md ""
H="$(curl -s -D - -o $TMP/tb.json -H "X-Correlation-Id: $CID" "$GW/api/v1/reports/trial-balance?asOf=2026-11-30")"
code "\$ curl -i -H 'X-Correlation-Id: $CID' '$GW/api/v1/reports/trial-balance?asOf=2026-11-30'
$(echo "$H" | grep -iE '^HTTP|^x-correlation-id|^x-frame-options|^x-content-type-options|^strict-transport' | tr -d '\r')
$(jq -c '{source, asOf, totalDebit, totalCredit, balanced}' $TMP/tb.json)" "http"
check "Header respons \`X-Correlation-Id: $CID\`" "$(echo "$H" | grep -qi "x-correlation-id: $CID" && echo 0 || echo 1)"
check "Security headers dari gateway (X-Frame-Options, nosniff, HSTS)" "$(echo "$H" | grep -qi 'x-frame-options: DENY' && echo "$H" | grep -qi 'nosniff' && echo 0 || echo 1)"
sleep 1
md ""
md "Log ketiga service dengan correlation ID yang sama:"
LOGS="$(grep -h "$CID" "$LOG_DIR/gateway.log" "$LOG_DIR/report-service.log" "$LOG_DIR/journal-service.log" | sed -E 's/^([0-9T:.-]+)[^ ]* +/\1 /' | cut -c1-230)"
code "$LOGS"
for n in gateway report-service journal-service; do
  check "ID muncul di log $n" "$(grep -q "$CID" "$LOG_DIR/$n.log" && echo 0 || echo 1)"
done

# ---------------------------------------------------------------- 2. Idempotency
echo "==> 2. Idempotency posting"
md ""
md "## 2. Posting ganda lewat gateway tetap satu mutasi"
md ""
TB_BEFORE="$(curl -s "$GW/api/v1/ledger/trial-balance?asOf=$TODAY" | jq -r '[.lines[] | select(.accountCode=="6201") | .debit][0] // 0')"
DRAFT="$(curl -s -X POST "$GW/api/v1/journals" -H 'Content-Type: application/json' -H "Idempotency-Key: create-$RUN_ID" -d "{
  \"entryDate\":\"$TODAY\",\"description\":\"Sewa gudang (uji idempotency $RUN_ID)\",
  \"lines\":[{\"accountCode\":\"6201\",\"debit\":1500000},{\"accountCode\":\"1102\",\"credit\":1500000}]}")"
ID="$(echo "$DRAFT" | jq -r .id)"; NO="$(echo "$DRAFT" | jq -r .entryNo)"
md "Jurnal DRAFT dibuat: id=$ID, entryNo=$NO (Beban Sewa 6201 debit 1.500.000)."
md ""
R1="$(curl -s -D $TMP/h1 -X POST -H "Idempotency-Key: post-$NO" "$GW/api/v1/journals/$ID/post")"
R2="$(curl -s -D $TMP/h2 -X POST -H "Idempotency-Key: post-$NO" "$GW/api/v1/journals/$ID/post")"
S1="$(head -1 $TMP/h1 | awk '{print $2}')"; S2="$(head -1 $TMP/h2 | awk '{print $2}')"
P1="$(grep -i idempotent-replayed $TMP/h1 | awk '{print $2}' | tr -d '\r')"
P2="$(grep -i idempotent-replayed $TMP/h2 | awk '{print $2}' | tr -d '\r')"
code "\$ for i in 1 2; do curl -s -X POST -H 'Idempotency-Key: post-$NO' $GW/api/v1/journals/$ID/post; done
#1 HTTP $S1  Idempotent-Replayed: $P1  $(echo "$R1" | jq -c '{id, entryNo, status, postedAt}')
#2 HTTP $S2  Idempotent-Replayed: $P2  $(echo "$R2" | jq -c '{id, entryNo, status, postedAt}')" "bash"
TB_AFTER="$(curl -s "$GW/api/v1/ledger/trial-balance?asOf=$TODAY" | jq -r '[.lines[] | select(.accountCode=="6201") | .debit][0] // 0')"
DELTA="$(echo "$TB_AFTER - $TB_BEFORE" | bc)"
md ""
md "Saldo Beban Sewa (6201) di neraca saldo: sebelum $TB_BEFORE, sesudah $TB_AFTER, selisih **$DELTA**."
md ""
check "Kedua request posting HTTP 200" "$( [ "$S1" = 200 ] && [ "$S2" = 200 ] && echo 0 || echo 1)"
check "Kedua respons identik (\`postedAt\` sama)" "$(is "$(echo "$R1" | jq -cS .)" "$(echo "$R2" | jq -cS .)")"
check "Request kedua ditandai \`Idempotent-Replayed: true\`" "$(is "$P2" true)"
check "GL tetap satu mutasi (selisih 6201 = 1500000)" "$(is "$(printf '%.0f' "$DELTA")" 1500000)"
RE="$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "Idempotency-Key: post-$NO" "$GW/api/v1/journals/1/post")"
check "Key yang sama untuk jurnal lain ditolak 409 (HTTP $RE)" "$(is "$RE" 409)"
NOKEY="$(curl -s -o /dev/null -w '%{http_code}' -X POST "$GW/api/v1/journals/$ID/post")"
check "Posting ulang tanpa key ditolak 422 (HTTP $NOKEY)" "$(is "$NOKEY" 422)"

# ---------------------------------------------------------------- 3. Service-to-service
echo "==> 3. Service-to-service"
md ""
md "## 3. Service-to-service: report-service -> journal-service"
md ""
LIVE="$(curl -s "$GW/api/v1/reports/trial-balance?asOf=2026-11-30" | jq -r .source)"
LEDGER="$(curl -s "$GW/api/v1/reports/ledger/1102?asOf=2026-11-30")"
code "OpenFeign (JournalClient)       GET /api/v1/reports/trial-balance -> source=$LIVE
HTTP Service Client (LedgerClient) GET /api/v1/reports/ledger/1102 -> $(echo "$LEDGER" | jq -c '{accountCode, entries: (.entries|length), endingBalance}')"
check "Trial balance LIVE via OpenFeign" "$(is "$LIVE" LIVE)"
check "Buku besar 1102 via HTTP Service Client (2 entri)" "$(is "$(echo "$LEDGER" | jq '.entries|length')" 2)"
NF="$(curl -s "$GW/api/v1/reports/ledger/9999?asOf=2026-11-30")"
code "GET /api/v1/reports/ledger/9999 -> $(echo "$NF" | jq -c '{status, title, detail}')"
check "404 dari journal-service diterjemahkan error decoder -> 404 (bukan 503)" "$(is "$(echo "$NF" | jq .status)" 404)"

# ---------------------------------------------------------------- 4. Kegagalan terarah
echo "==> 4. Kegagalan terarah (journal-service dimatikan)"
md ""
md "## 4. Kegagalan terarah"
md ""
md "### 4a. journal-service dimatikan"
md ""
stop_service journal-service
SNAP="$(curl -s -H "X-Correlation-Id: $CID-journal-down" "$GW/api/v1/reports/trial-balance?asOf=2026-11-30")"
LDOWN="$(curl -s -w '\nHTTP %{http_code}' -H "X-Correlation-Id: $CID-ledger-down" "$GW/api/v1/reports/ledger/1102?asOf=2026-11-30")"
code "GET /api/v1/reports/trial-balance?asOf=2026-11-30 -> $(echo "$SNAP" | jq -c '{source, lastUpdatedAt, balanced}')
GET /api/v1/reports/ledger/1102?asOf=2026-11-30   -> $(echo "$LDOWN" | tail -1) $(echo "$LDOWN" | head -1 | jq -c '{title, detail, correlationId}')"
check "Trial balance tetap tersaji dari SNAPSHOT (Feign fallback)" "$(is "$(echo "$SNAP" | jq -r .source)" SNAPSHOT)"
check "Buku besar -> 503 jelas setelah retry (bukan timeout panjang/data palsu)" "$(echo "$LDOWN" | tail -1 | grep -q 503 && echo 0 || echo 1)"
NEW="$(curl -s -w '\nHTTP %{http_code}' "$GW/api/v1/reports/trial-balance?asOf=2020-01-31")"
check "Tanggal tanpa snapshot -> 503 ProblemDetail" "$(echo "$NEW" | tail -1 | grep -q 503 && echo 0 || echo 1)"
md ""
md "Log report-service (retry @Retry max-attempts=3 lalu fallback):"
code "$(grep -h "$CID-ledger-down" "$LOG_DIR/report-service.log" | sed -E 's/^([0-9T:.-]+)[^ ]* +/\1 /' | cut -c1-230)"

echo "==> 4b. report-service dimatikan"
md ""
md "### 4b. report-service dimatikan (gateway fallback)"
md ""
stop_service report-service
FB="$(curl -s -w '\nHTTP %{http_code}' -H "X-Correlation-Id: $CID-report-down" "$GW/api/v1/reports/trial-balance?asOf=2026-11-30")"
code "\$ curl -i '$GW/api/v1/reports/trial-balance?asOf=2026-11-30'
$(echo "$FB" | tail -1)
$(echo "$FB" | head -1 | jq .)" "http"
check "Gateway mengembalikan 503 ProblemDetail dengan correlationId" "$( [ "$(echo "$FB" | head -1 | jq -r .correlationId)" = "$CID-report-down" ] && echo "$FB" | tail -1 | grep -q 503 && echo 0 || echo 1)"
for i in 1 2 3 4 5; do curl -s -o /dev/null "$GW/api/v1/reports/trial-balance?asOf=2026-11-30"; done

# ---------------------------------------------------------------- 5. Circuit breaker
echo "==> 5. Status circuit breaker"
md ""
md "## 5. Status circuit breaker"
md ""
GCB="$(curl -s "$GW/actuator/circuitbreakers" | jq -c '.circuitBreakers | to_entries | map({(.key): .value.state}) | add')"
code "GET $GW/actuator/circuitbreakers -> $GCB"
check "reportCB di gateway OPEN setelah kegagalan beruntun" "$(is "$(echo "$GCB" | jq -r .reportCB)" OPEN)"

echo "==> Menyalakan kembali journal-service & report-service..."
start_service journal-service 8082
start_service report-service 8083
RCB="$(curl -s http://localhost:8083/actuator/circuitbreakers | jq -c '.circuitBreakers | to_entries | map({(.key): .value.state}) | add')"
code "GET http://localhost:8083/actuator/circuitbreakers (setelah restart) -> $RCB"

md ""
md "## Ringkasan"
md ""
md "**$PASS lulus, $FAIL gagal.** Kriteria: request end-to-end berhasil, kegagalan terkontrol dengan respons jelas,"
md "dan posting ganda tetap satu kali."
printf '\nSelesai: %s lulus, %s gagal. Hasil: %s\n' "$PASS" "$FAIL" "docs/sesi9-test-result.md"
[ "$FAIL" = 0 ]
