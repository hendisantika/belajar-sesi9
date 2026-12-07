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
}
