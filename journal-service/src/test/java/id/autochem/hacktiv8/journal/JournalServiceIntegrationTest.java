package id.autochem.hacktiv8.journal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Created by IntelliJ IDEA.
 * Project : journal-service
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 08/12/26
 * Time: 04.10
 */
/**
 * End-to-end journal-service dengan PostgreSQL asli: Flyway + seed, posting, trial balance & aturan bisnis.
 * Tanggal "hari ini" dikunci ke 2026-12-03 agar test deterministik. Dilewati bila Docker tidak tersedia.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class JournalServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine3.24");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-03T03:00:00Z"), ZoneId.of("Asia/Jakarta"));
        }
    }

    @Value("${local.server.port}")
    int port;

    RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> getJson(String uri) {
        return client().get().uri(uri).retrieve().body(Map.class);
    }

    /** POST tanpa melempar exception untuk 4xx, agar status & ProblemDetail bisa diperiksa. */
    @SuppressWarnings("unchecked")
    ResponseEntity<Map<String, Object>> postJson(String uri, Object body) {
        return client().post().uri(uri).contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .body((Map<String, Object>) res.bodyTo(Map.class)));
    }

    @SuppressWarnings("unchecked")
    static BigDecimal debitOf(Map<String, Object> trialBalance, String accountCode) {
        return ((List<Map<String, Object>>) trialBalance.get("lines")).stream()
                .filter(l -> accountCode.equals(l.get("accountCode")))
                .map(l -> new BigDecimal(l.get("debit").toString()))
                .findFirst().orElse(BigDecimal.ZERO);
    }

    @Test
    void seededTrialBalanceIsBalanced() {
        Map<String, Object> tb = getJson("/api/v1/ledger/trial-balance?asOf=2026-11-30");

        assertThat(tb.get("balanced")).isEqualTo(true);
        assertThat(new BigDecimal(tb.get("totalDebit").toString())).isEqualByComparingTo("700000000");
        assertThat(new BigDecimal(tb.get("totalCredit").toString())).isEqualByComparingTo("700000000");
        assertThat((List<?>) tb.get("lines")).hasSize(8);
    }

    @Test
    void accountsArePaged() {
        Map<String, Object> page = getJson("/api/v1/accounts?size=5");

        assertThat((List<?>) page.get("content")).hasSize(5);
        assertThat(page.get("totalElements")).isEqualTo(10);
    }

    @Test
    void createThenPostJournalUpdatesLedger() {
        var created = postJson("/api/v1/journals", Map.of(
                "entryDate", "2026-12-01",
                "description", "Bayar sewa gudang Desember",
                "lines", List.of(
                        Map.of("accountCode", "6201", "debit", 15000000),
                        Map.of("accountCode", "1102", "credit", 15000000))));
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        assertThat(created.getBody()).containsEntry("status", "DRAFT");

        // DRAFT belum masuk ledger
        Map<String, Object> before = getJson("/api/v1/ledger/trial-balance?asOf=2026-12-01");
        assertThat(new BigDecimal(before.get("totalDebit").toString())).isEqualByComparingTo("700000000");

        var id = created.getBody().get("id");
        var posted = postJson("/api/v1/journals/" + id + "/post", Map.of());
        assertThat(posted.getStatusCode().value()).isEqualTo(200);
        assertThat(posted.getBody()).containsEntry("status", "POSTED");

        // Neraca saldo memakai saldo BERSIH: Bank 475 jt -> 460 jt, Beban Sewa 0 -> 15 jt (total tetap 700 jt)
        Map<String, Object> after = getJson("/api/v1/ledger/trial-balance?asOf=2026-12-01");
        assertThat(after.get("balanced")).isEqualTo(true);
        assertThat(debitOf(after, "1102")).isEqualByComparingTo("460000000");
        assertThat(debitOf(after, "6201")).isEqualByComparingTo("15000000");
        assertThat(new BigDecimal(after.get("totalDebit").toString())).isEqualByComparingTo("700000000");

        var postedAgain = postJson("/api/v1/journals/" + id + "/post", Map.of());
        assertThat(postedAgain.getStatusCode().value()).isEqualTo(422);
    }

    @Test
    void unbalancedJournalIsRejected() {
        var res = postJson("/api/v1/journals", Map.of(
                "entryDate", "2026-12-01",
                "description", "Tidak balance",
                "lines", List.of(
                        Map.of("accountCode", "6201", "debit", 100),
                        Map.of("accountCode", "1102", "credit", 90))));

        assertThat(res.getStatusCode().value()).isEqualTo(422);
        assertThat(res.getBody().get("detail").toString()).contains("tidak balance");
    }

    @Test
    void backdateBeyondConfiguredDaysIsRejected() {
        var res = postJson("/api/v1/journals", Map.of(
                "entryDate", "2026-11-20",
                "description", "Terlalu lama",
                "lines", List.of(
                        Map.of("accountCode", "6201", "debit", 100),
                        Map.of("accountCode", "1102", "credit", 100))));

        assertThat(res.getStatusCode().value()).isEqualTo(422);
        assertThat(res.getBody().get("detail").toString()).contains("batas backdate 7 hari");
    }

    @Test
    void unknownAccountReturns404AndInvalidRequestReturns400() {
        var unknown = postJson("/api/v1/journals", Map.of(
                "entryDate", "2026-12-01",
                "description", "Akun tidak ada",
                "lines", List.of(
                        Map.of("accountCode", "9999", "debit", 100),
                        Map.of("accountCode", "1102", "credit", 100))));
        assertThat(unknown.getStatusCode().value()).isEqualTo(404);

        var invalid = postJson("/api/v1/journals", Map.of("description", ""));
        assertThat(invalid.getStatusCode().value()).isEqualTo(400);
    }

    /** POST dengan header tambahan; status, header & body dikembalikan apa adanya (4xx tidak dilempar). */
    @SuppressWarnings("unchecked")
    ResponseEntity<Map<String, Object>> postWithHeaders(String uri, Object body, Map<String, String> headers) {
        return client().post().uri(uri).contentType(MediaType.APPLICATION_JSON)
                .headers(h -> headers.forEach(h::set)).body(body)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).headers(res.getHeaders())
                        .body((Map<String, Object>) res.bodyTo(Map.class)));
    }

    Map<String, Object> draft(String description, int amount) {
        return Map.of(
                "entryDate", "2026-12-02",
                "description", description,
                "lines", List.of(
                        Map.of("accountCode", "6201", "debit", amount),
                        Map.of("accountCode", "1101", "credit", amount)));
    }

    @Test
    void duplicatePostingWithSameIdempotencyKeyIsOneMutation() {
        var created = postJson("/api/v1/journals", draft("Sewa idempotent", 1000000));
        var id = created.getBody().get("id");
        var key = Map.of("Idempotency-Key", "post-JV-" + id);
        BigDecimal rentBefore = debitOf(getJson("/api/v1/ledger/trial-balance?asOf=2026-12-02"), "6201");

        var first = postWithHeaders("/api/v1/journals/" + id + "/post", Map.of(), key);
        var second = postWithHeaders("/api/v1/journals/" + id + "/post", Map.of(), key);

        assertThat(first.getStatusCode().value()).isEqualTo(200);
        assertThat(second.getStatusCode().value()).isEqualTo(200);
        assertThat(first.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("false");
        assertThat(second.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(second.getBody()).isEqualTo(first.getBody());                  // kedua respons sama

        BigDecimal rentAfter = debitOf(getJson("/api/v1/ledger/trial-balance?asOf=2026-12-02"), "6201");
        assertThat(rentAfter.subtract(rentBefore)).isEqualByComparingTo("1000000"); // GL tetap satu mutasi
    }

    @Test
    void concurrentDuplicatePostingsProduceExactlyOneLedgerMutation() throws Exception {
        var id = postJson("/api/v1/journals", draft("Sewa paralel", 2000000)).getBody().get("id");
        var key = Map.of("Idempotency-Key", "post-paralel-" + id);
        BigDecimal before = debitOf(getJson("/api/v1/ledger/trial-balance?asOf=2026-12-02"), "6201");

        try (ExecutorService pool = Executors.newFixedThreadPool(5)) {
            var futures = IntStream.range(0, 5)
                    .mapToObj(i -> pool.submit(() -> postWithHeaders("/api/v1/journals/" + id + "/post", Map.of(), key)))
                    .toList();
            for (var f : futures) {
                assertThat(f.get().getStatusCode().value()).isEqualTo(200);
            }
        }

        BigDecimal after = debitOf(getJson("/api/v1/ledger/trial-balance?asOf=2026-12-02"), "6201");
        assertThat(after.subtract(before)).isEqualByComparingTo("2000000");
    }

    @Test
    void duplicateCreateWithSameKeyCreatesOneJournalAndReusedKeyIsConflict() {
        var key = Map.of("Idempotency-Key", "create-sewa-001");
        var first = postWithHeaders("/api/v1/journals", draft("Sewa create idempotent", 500000), key);
        var second = postWithHeaders("/api/v1/journals", draft("Sewa create idempotent", 500000), key);

        assertThat(first.getStatusCode().value()).isEqualTo(201);
        assertThat(second.getStatusCode().value()).isEqualTo(201);
        assertThat(second.getBody().get("id")).isEqualTo(first.getBody().get("id"));
        assertThat(second.getBody().get("entryNo")).isEqualTo(first.getBody().get("entryNo"));

        var reused = postWithHeaders("/api/v1/journals", draft("Request lain, key sama", 750000), key);
        assertThat(reused.getStatusCode().value()).isEqualTo(409);
        assertThat(reused.getBody()).containsEntry("title", "Idempotency Key Conflict");
    }

    @Test
    void failedPostingDoesNotConsumeIdempotencyKey() {
        var key = Map.of("Idempotency-Key", "post-tidak-ada");
        assertThat(postWithHeaders("/api/v1/journals/999999/post", Map.of(), key).getStatusCode().value()).isEqualTo(404);
        assertThat(postWithHeaders("/api/v1/journals/999999/post", Map.of(), key).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void invalidIdempotencyKeyIsRejected() {
        var res = postWithHeaders("/api/v1/journals/1/post", Map.of(), Map.of("Idempotency-Key", "spasi tidak boleh"));
        assertThat(res.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void correlationIdIsEchoedAndIncludedInErrors() {
        var res = postWithHeaders("/api/v1/journals/999999/post", Map.of(), Map.of("X-Correlation-Id", "trace-journal-1"));

        assertThat(res.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("trace-journal-1");
        assertThat(res.getBody()).containsEntry("correlationId", "trace-journal-1");
    }

    @Test
    @SuppressWarnings("unchecked")
    void accountLedgerHasRunningBalanceAndUnknownAccountIs404() {
        List<Map<String, Object>> bank = client().get().uri("/api/v1/ledger/1102?asOf=2026-11-30")
                .retrieve().body(List.class);

        assertThat(bank).hasSize(2);
        assertThat(bank.get(0)).containsEntry("entryNo", "JV-2026-0001");
        assertThat(new BigDecimal(bank.get(1).get("balance").toString())).isEqualByComparingTo("475000000");

        int status = client().get().uri("/api/v1/ledger/9999?asOf=2026-11-30")
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(status).isEqualTo(404);
    }
}
