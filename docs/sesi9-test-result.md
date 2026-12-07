# Hasil Uji Sesi 9 — Gateway, OpenFeign, Resilience & Idempotency

Dijalankan: 08-12-2026 05:43:37 WIB lewat `./scenario-test.sh` terhadap stack lokal
(`./start-all.sh`: config-server, eureka, auth/journal/report-service, gateway, PostgreSQL).
Semua request lewat gateway `http://localhost:8080`.

## 1. Correlation ID dari gateway sampai service terakhir

```http
$ curl -i -H 'X-Correlation-Id: demo-sesi9-054337' 'http://localhost:8080/api/v1/reports/trial-balance?asOf=2026-11-30'
HTTP/1.1 200 OK
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
X-Correlation-Id: demo-sesi9-054337
Strict-Transport-Security: max-age=631138519
{"source":"LIVE","asOf":"2026-11-30","totalDebit":700000000,"totalCredit":700000000,"balanced":true}
```
- ✅ Header respons `X-Correlation-Id: demo-sesi9-054337`
- ✅ Security headers dari gateway (X-Frame-Options, nosniff, HSTS)

Log ketiga service dengan correlation ID yang sama:
```
2026-12-08T05:43:37.639 INFO 53997 --- [gateway] [ctor-http-nio-7] [gateway,] i.a.h.g.filter.AccessLogGlobalFilter     : [demo-sesi9-054337] GET /api/v1/reports/trial-balance -> 200 OK via report (20 ms)
2026-12-08T05:43:37.620 INFO 53927 --- [report-service] [nio-8083-exec-6] [report-service,demo-sesi9-054337] i.a.h.report.report.TrialBalanceService  : Ambil neraca saldo 2026-11-30 dari journal-service (OpenFeign)
2026-12-08T05:43:37.621 DEBUG 53927 --- [report-service] [nio-8083-exec-6] [report-service,demo-sesi9-054337] i.a.h.report.client.JournalClient        : [JournalClient#trialBalance] ---> GET http://journal-service/api/v1/ledger/tr
2026-12-08T05:43:37.628 DEBUG 53927 --- [report-service] [nio-8083-exec-6] [report-service,demo-sesi9-054337] i.a.h.report.client.JournalClient        : [JournalClient#trialBalance] <--- HTTP/1.1 200 (6ms)
2026-12-08T05:43:37.626 INFO 53923 --- [journal-service] [nio-8082-exec-6] [journal-service,demo-sesi9-054337] i.a.h.journal.ledger.LedgerService       : Neraca saldo per 2026-11-30 dihitung: 8 akun, balanced=true
```
- ✅ ID muncul di log gateway
- ✅ ID muncul di log report-service
- ✅ ID muncul di log journal-service

## 2. Posting ganda lewat gateway tetap satu mutasi

Jurnal DRAFT dibuat: id=13, entryNo=JV-2026-0013 (Beban Sewa 6201 debit 1.500.000).

```bash
$ for i in 1 2; do curl -s -X POST -H 'Idempotency-Key: post-JV-2026-0013' http://localhost:8080/api/v1/journals/13/post; done
#1 HTTP 200  Idempotent-Replayed: false  {"id":13,"entryNo":"JV-2026-0013","status":"POSTED","postedAt":"2026-12-07T22:43:38.928843Z"}
#2 HTTP 200  Idempotent-Replayed: true  {"id":13,"entryNo":"JV-2026-0013","status":"POSTED","postedAt":"2026-12-07T22:43:38.928843Z"}
```

Saldo Beban Sewa (6201) di neraca saldo: sebelum 10500000, sesudah 12000000, selisih **1500000**.

- ✅ Kedua request posting HTTP 200
- ✅ Kedua respons identik (`postedAt` sama)
- ✅ Request kedua ditandai `Idempotent-Replayed: true`
- ✅ GL tetap satu mutasi (selisih 6201 = 1500000)
- ✅ Key yang sama untuk jurnal lain ditolak 409 (HTTP 409)
- ✅ Posting ulang tanpa key ditolak 422 (HTTP 422)

## 3. Service-to-service: report-service -> journal-service

```
OpenFeign (JournalClient)       GET /api/v1/reports/trial-balance -> source=LIVE
HTTP Service Client (LedgerClient) GET /api/v1/reports/ledger/1102 -> {"accountCode":"1102","entries":2,"endingBalance":475000000}
```
- ✅ Trial balance LIVE via OpenFeign
- ✅ Buku besar 1102 via HTTP Service Client (2 entri)
```
GET /api/v1/reports/ledger/9999 -> {"status":404,"title":"Not Found","detail":"Data tidak ditemukan di journal-service"}
```
- ✅ 404 dari journal-service diterjemahkan error decoder -> 404 (bukan 503)

## 4. Kegagalan terarah

### 4a. journal-service dimatikan

```
GET /api/v1/reports/trial-balance?asOf=2026-11-30 -> {"source":"SNAPSHOT","lastUpdatedAt":"2026-12-07T22:43:39.144751Z","balanced":true}
GET /api/v1/reports/ledger/1102?asOf=2026-11-30   -> HTTP 503 {"title":"Service Unavailable","detail":"Data buku besar sementara tidak tersedia","correlationId":"demo-sesi9-054337-ledger-down"}
```
- ✅ Trial balance tetap tersaji dari SNAPSHOT (Feign fallback)
- ✅ Buku besar -> 503 jelas setelah retry (bukan timeout panjang/data palsu)
- ✅ Tanggal tanpa snapshot -> 503 ProblemDetail

Log report-service (retry @Retry max-attempts=3 lalu fallback):
```
2026-12-08T05:43:43.420 INFO 53927 --- [report-service] [nio-8083-exec-2] [report-service,demo-sesi9-054337-ledger-down] i.a.hacktiv8.report.ledger.LedgerFacade  : Ambil buku besar 1102 per 2026-11-30 dari journal-service
2026-12-08T05:43:43.422 WARN 53927 --- [report-service] [nio-8083-exec-2] [report-service,demo-sesi9-054337-ledger-down] i.a.hacktiv8.report.ledger.LedgerFacade  : Buku besar 1102 gagal diambil: org.springframework.web.client.Reso
2026-12-08T05:43:43.727 INFO 53927 --- [report-service] [nio-8083-exec-2] [report-service,demo-sesi9-054337-ledger-down] i.a.hacktiv8.report.ledger.LedgerFacade  : Ambil buku besar 1102 per 2026-11-30 dari journal-service
2026-12-08T05:43:43.731 WARN 53927 --- [report-service] [nio-8083-exec-2] [report-service,demo-sesi9-054337-ledger-down] i.a.hacktiv8.report.ledger.LedgerFacade  : Buku besar 1102 gagal diambil: org.springframework.web.client.Reso
2026-12-08T05:43:44.038 INFO 53927 --- [report-service] [nio-8083-exec-2] [report-service,demo-sesi9-054337-ledger-down] i.a.hacktiv8.report.ledger.LedgerFacade  : Ambil buku besar 1102 per 2026-11-30 dari journal-service
2026-12-08T05:43:44.044 WARN 53927 --- [report-service] [nio-8083-exec-2] [report-service,demo-sesi9-054337-ledger-down] i.a.hacktiv8.report.ledger.LedgerFacade  : Buku besar 1102 gagal diambil: org.springframework.web.client.Reso
```

### 4b. report-service dimatikan (gateway fallback)

```http
$ curl -i 'http://localhost:8080/api/v1/reports/trial-balance?asOf=2026-11-30'
HTTP 503
{
  "detail": "Layanan laporan sementara tidak tersedia. Silakan coba beberapa saat lagi.",
  "instance": "/api/v1/reports/trial-balance",
  "status": 503,
  "title": "Service Unavailable",
  "service": "report",
  "correlationId": "demo-sesi9-054337-report-down"
}
```
- ✅ Gateway mengembalikan 503 ProblemDetail dengan correlationId

## 5. Status circuit breaker

```
GET http://localhost:8080/actuator/circuitbreakers -> {"authCB":"CLOSED","journalCB":"CLOSED","reportCB":"OPEN"}
```
- ✅ reportCB di gateway OPEN setelah kegagalan beruntun
```
GET http://localhost:8083/actuator/circuitbreakers (setelah restart) -> {"journal":"CLOSED"}
```

## Ringkasan

**19 lulus, 0 gagal.** Kriteria: request end-to-end berhasil, kegagalan terkontrol dengan respons jelas,
dan posting ganda tetap satu kali.
