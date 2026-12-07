# belajar-sesi9

Belajar Sesi 9 - Spring Boot Training: **API Gateway, OpenFeign, Resilience & Idempotency**.

Melanjutkan deliverable Sesi 8 (gateway + Eureka + Config Server + auth/journal/report-service). Sesi ini
menambahkan: route Java DSL, global filter correlation ID & access log, timeout/retry/circuit breaker/fallback
di gateway, security headers/batas payload/CORS, HTTP client deklaratif (OpenFeign & Spring HTTP Service Client)
dengan Resilience4j + error decoder, serta **Idempotency-Key** agar posting ganda tetap satu mutasi.

- Hasil uji end-to-end (deliverable): **[docs/sesi9-test-result.md](docs/sesi9-test-result.md)**
- Arsitektur & keputusan desain: [docs/architecture.md](docs/architecture.md) (bagian 9)
- Kontrak API: [`journal-service/openapi.yml`](journal-service/openapi.yml), [`report-service/openapi.yml`](report-service/openapi.yml),
  [`auth-service/openapi.yml`](auth-service/openapi.yml)

## Stack

| Komponen          | Versi                                                    |
|-------------------|----------------------------------------------------------|
| Java              | 25                                                       |
| Spring Boot       | 4.2.0                                                    |
| Spring Cloud      | 2026.0.0 (Gateway Server WebFlux, OpenFeign 5.1, CircuitBreaker 5.1) |
| Resilience4j      | 2.4.0 (`resilience4j-spring-boot4`)                      |
| PostgreSQL        | 19 (`postgres:19-alpine3.24`), Flyway per service        |

## Struktur

```
belajar-sesi9/
├── config-repo/            konfigurasi terpusat (Config Server, profile native)
├── config-server/  :8888   eureka-server/ :8761
├── gateway/        :8080   GatewayRoutesConfig (Java DSL), CorrelationIdGlobalFilter, AccessLogGlobalFilter,
│                           FallbackController, Resilience4j (authCB, journalCB, reportCB)
├── auth-service/   :8081   user & role (+ CorrelationIdFilter)
├── journal-service/:8082   COA, jurnal, posting, ledger + IdempotencyService (tabel idempotency_key)
├── report-service/ :8083   JournalClient (OpenFeign) + fallbackFactory + JournalErrorDecoder,
│                           LedgerClient (@HttpExchange) + LedgerFacade (@CircuitBreaker/@Retry)
├── scenario-test.sh        Step 10: uji kegagalan & idempotency -> docs/sesi9-test-result.md
└── start-all.sh / stop-all.sh
```

## Peta materi → kode

| Step | Materi                                   | Lokasi                                                                                         |
|------|------------------------------------------|------------------------------------------------------------------------------------------------|
| 1    | Route Java DSL (+ strangler fig `/legacy/**`) | `gateway/.../config/GatewayRoutesConfig.java`                                             |
| 2    | Global filter correlation ID             | `gateway/.../filter/CorrelationIdGlobalFilter.java`, `*/common/CorrelationIdFilter.java` (MDC) |
| 3    | Global filter access log                 | `gateway/.../filter/AccessLogGlobalFilter.java`                                                |
| 4    | Timeout, retry (GET), circuit breaker    | `gateway/src/main/resources/application.yml`, `GatewayRoutesConfig#retryGetOnly`                |
| 5    | Fallback 503 (ProblemDetail)             | `gateway/.../web/FallbackController.java`                                                      |
| 6    | SecureHeaders, RequestSize 2MB, CORS     | `GatewayRoutesConfig#edge`, `globalcors` di `application.yml`                                  |
| 7    | OpenFeign via Eureka + fallbackFactory   | `report-service/.../client/JournalClient.java`, `JournalClientFallback.java`                   |
| 8    | Konfigurasi Feign & circuit breaker      | `report-service/src/main/resources/application.yml`                                            |
| 9    | Error decoder                            | `report-service/.../client/JournalErrorDecoder.java`, `common/GlobalExceptionHandler.java`      |
| 10   | Uji kegagalan & idempotency              | `scenario-test.sh`, `*IntegrationTest`, `GatewayResilienceTest`                                |
| –    | HTTP Service Client vs OpenFeign         | `report-service/.../client/LedgerClient.java`, `HttpClientConfig.java`, `ledger/LedgerFacade.java` |
| –    | Idempotency-Key                          | `journal-service/.../idempotency/IdempotencyService.java`, migrasi `V3_..._create_idempotency_key.sql` |

## Endpoint baru / berubah (via gateway `http://localhost:8080`)

| Method | Path                                               | Keterangan                                                                 |
|--------|----------------------------------------------------|----------------------------------------------------------------------------|
| POST   | `/api/v1/journals` + header `Idempotency-Key`      | Request duplikat mengembalikan jurnal yang sama (201, `Idempotent-Replayed: true`) |
| POST   | `/api/v1/journals/{id}/post` + `Idempotency-Key`   | Posting ganda → respons sama, ledger satu mutasi; key dipakai ulang untuk request lain → 409 |
| GET    | `/api/v1/ledger/{accountCode}?asOf=`               | Buku besar per akun + saldo berjalan (journal-service)                     |
| GET    | `/api/v1/reports/ledger/{accountCode}?asOf=`       | Buku besar via HTTP Service Client + `@CircuitBreaker`/`@Retry`            |
| GET    | `/api/v1/reports/trial-balance?asOf=`              | Kini via OpenFeign; journal-service mati → snapshot / 503                  |
| GET    | `/actuator/circuitbreakers` (gateway :8080, report :8083) | Status circuit breaker                                              |

Semua error memakai **error contract yang sama** (RFC 9457 `application/problem+json`) termasuk `correlationId`,
baik dari gateway (fallback 503), journal-service, maupun report-service.

## Swagger UI terpusat

Semua kontrak API bisa dibuka dari satu tempat di gateway: **http://localhost:8080/swagger-ui**. Pilih service
lewat dropdown *Select a definition*. Kontrak yang terbuka pertama adalah `journal-service`.

```
Browser ──> gateway :8080 /swagger-ui            (springdoc-openapi-starter-webflux-ui)
               ├─ /auth-service/openapi.yml     ──> lb://auth-service/openapi.yml
               ├─ /journal-service/openapi.yml  ──> lb://journal-service/openapi.yml
               └─ /report-service/openapi.yml   ──> lb://report-service/openapi.yml
```

- **Contract-first:** setiap service menyimpan `openapi.yml` di root module, ikut dimasukkan ke build lewat
  `pom.xml`, lalu disajikan di `/openapi.yml` tanpa login.
- **Konfigurasi:** `springdoc.swagger-ui.urls` dan route kontrak `*-openapi` ada di
  `gateway/src/main/resources/application.yml`. Route-route ini dicari lewat Eureka, jadi tidak ada host/port yang di-hardcode.
- **Try it out lewat gateway:** server default di setiap kontrak adalah `http://localhost:8080`. Request dari
  Swagger memakai origin yang sama (tanpa CORS) dan tetap mendapat correlation ID, circuit breaker, dan security headers.
  Endpoint yang butuh login memakai HTTP Basic, mis. `budi` / `secret`.
- **Kontrak Sesi 9** sudah tercantum: header `Idempotency-Key` & `Idempotent-Replayed`, respons 409,
  `GET /api/v1/ledger/{accountCode}`, `GET /api/v1/reports/ledger/{accountCode}`, dan `correlationId` di ProblemDetail.
- **Swagger UI per service** tetap ada untuk debugging langsung: `http://localhost:8081/swagger-ui` (auth),
  `:8082` (journal), `:8083` (report).
- **Test:** `GatewayRoutingTest` mengecek ketiga route `openapi.yml`, `/v3/api-docs/swagger-config`, dan
  `/swagger-ui` → `index.html`.

## Keputusan resilience

- **Timeout wajib**: gateway connect 2s / response 5s, TimeLimiter 4s; Feign connect 2s / read 3s (journal-service);
  `LedgerClient` connect 2s / read 5s.
- **Urutan filter gateway: `CircuitBreaker(Retry(call))`**. Bila Retry di luar, respons 503 dari fallback ikut
  di-retry padahal sudah ter-commit (`UnsupportedOperationException`).
- **Retry hanya GET, hanya untuk koneksi gagal / 502**. 503 dari service tidak di-retry di gateway karena
  report-service sudah me-retry sendiri; menumpuk retry = *retry amplification* (3 × 3 = 9 panggilan).
- **4xx bukan gangguan layanan**: tidak di-retry dan tidak membuka circuit (`ignore-exceptions`), diteruskan ke
  client sebagai 400/404/409 (bukan disamarkan menjadi 503/snapshot).
- **Fallback = error jelas, bukan data palsu** (data keuangan). Pengecualian: trial balance memakai *snapshot*
  read model yang diberi label `source: SNAPSHOT` + `lastUpdatedAt`.
- `default-filters` YAML **tidak** berlaku untuk route Java DSL, sehingga SecureHeaders/RequestSize/Dedupe
  dipasang eksplisit lewat `GatewayRoutesConfig#edge`.
- Feign memakai `spring.cloud.circuitbreaker.resilience4j.disable-thread-pool=true` agar MDC (correlation ID) &
  header `Authorization` tetap terbawa (panggilan di thread request).

## Flyway

Format nama migrasi: **`Vx_DDMMYYYY_HHMM__description.sql`** (Flyway membaca versi `x.DDMMYYYY.HHMM`).

| Service         | Migrasi                                                                                           |
|-----------------|---------------------------------------------------------------------------------------------------|
| auth-service    | `V1_08122026_0402__create_users.sql`, `V2_08122026_0403__seed_users.sql`                          |
| journal-service | `V1_08122026_0404__create_journal_schema.sql`, `V2_08122026_0405__seed_lab_data.sql`, `V3_08122026_0406__create_idempotency_key.sql` |
| report-service  | `V1_08122026_0407__create_trial_balance_snapshot.sql`                                              |

Migrasi baru: naikkan `x` dan isi tanggal & jam saat file dibuat, mis. `V4_15122026_0930__add_journal_reference.sql`.

## Menjalankan

```bash
./start-all.sh                          # build bila perlu, PostgreSQL (docker), semua service
POSTGRES_PORT=55432 ./start-all.sh      # bila port 5432 sudah dipakai PostgreSQL lokal
./scenario-test.sh                      # Step 10 -> docs/sesi9-test-result.md
./stop-all.sh [--db]
```

Contoh manual (Step 10):

```bash
# 1. Correlation ID: satu ID terlihat di log gateway, report, dan journal
curl -i -H "X-Correlation-Id: demo-1" "http://localhost:8080/api/v1/reports/trial-balance?asOf=2026-11-30"
grep demo-1 logs/*.log

# 2. Kegagalan terarah: hentikan report-service lalu panggil lagi -> 503 ProblemDetail dari gateway
curl -i "http://localhost:8080/api/v1/reports/trial-balance?asOf=2026-11-30"

# 3. Status circuit breaker
curl http://localhost:8080/actuator/circuitbreakers

# 4. Idempotency: request posting yang sama dua kali -> kedua respons sama, GL tetap satu mutasi
for i in 1 2; do curl -s -X POST -H "Idempotency-Key: post-JV-77" http://localhost:8080/api/v1/journals/77/post; echo; done
```

## Test

```bash
./mvnw verify      # unit + integration (Testcontainers PostgreSQL, dilewati bila Docker tidak ada)
```

| Module          | Test utama                                                                                       |
|-----------------|--------------------------------------------------------------------------------------------------|
| gateway         | `GatewayRoutingTest`, `GatewayResilienceTest` (correlation ID, retry GET, 503 fallback, circuit OPEN, security headers, CORS, 413) |
| journal-service | `JournalServiceIntegrationTest` (idempotency posting & create, 5 request paralel = 1 mutasi, 409, ledger per akun) |
| report-service  | `ReportServiceIntegrationTest` (Feign fallback/snapshot, error decoder, retry, circuit OPEN, propagasi header), `JournalErrorDecoderTest` |

Hasil terakhir di `main`:

| Module          | Test | Status |
|-----------------|-----:|--------|
| config-server   | 1    | ✅     |
| eureka-server   | 1    | ✅     |
| auth-service    | 5    | ✅     |
| journal-service | 22   | ✅     |
| report-service  | 17   | ✅     |
| gateway         | 21   | ✅     |
| **Total**       | **67** | ✅   |

Skenario end-to-end `./scenario-test.sh`: **19 lulus, 0 gagal** (detail di [docs/sesi9-test-result.md](docs/sesi9-test-result.md)).

> **Tips:** selalu jalankan `./mvnw clean verify` setelah pindah commit/branch atau setelah me-rename file migrasi.
> Tanpa `clean`, `target/classes/db/migration` masih menyimpan migrasi bernama lama di samping yang baru, sehingga
> Flyway menjalankan keduanya dan test gagal dengan `relation "users" already exists`.

## Riwayat commit

Satu commit per task, masing-masing terhubung ke GitHub issue (format `#<issue> | @<user> | type(scope): pesan <emoji>`).

| Issue | Commit    | Task                                                                    |
|-------|-----------|-------------------------------------------------------------------------|
| #2    | `fc8bf20` | chore(project): setup multi-module Spring Cloud dari deliverable Sesi 8 |
| #3    | `d6c6be1` | refactor(flyway): rename migrasi ke `Vx_DDMMYYYY_HHMM__description.sql` |
| #4    | `5ce60c0` | feat(observability): correlation ID + MDC di semua service              |
| #5    | `68ad72a` | feat(gateway): route Java DSL, global filter correlation ID & access log |
| #6    | `b48e1bb` | feat(gateway): timeout, retry GET, circuit breaker & fallback 503       |
| #7    | `c31bd40` | feat(gateway): security headers, batas payload & CORS                   |
| #8    | `b774109` | feat(journal): Idempotency-Key untuk create & posting jurnal            |
| #9    | `e8c24b6` | feat(journal): buku besar per akun dengan saldo berjalan                |
| #10   | `ec60338` | feat(report): OpenFeign JournalClient + fallbackFactory + error decoder |
| #11   | `ebd7500` | feat(report): Spring HTTP Service Client + `@CircuitBreaker`/`@Retry`   |
| #12   | `c3982bf` | chore(scripts): container PostgreSQL Sesi 9 & readiness start-all       |
| #13   | `32c7ab5` | test(e2e): `scenario-test.sh` & hasil uji kegagalan/idempotency         |
| #14   | `3df48d8` | docs(readme): dokumentasi Sesi 9 & arsitektur resilience                |
