package id.autochem.hacktiv8.report;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Created by IntelliJ IDEA.
 * Project : report-service
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 08/12/26
 * Time: 04.10
 */
/**
 * report-service memanggil "http://journal-service" lewat @LoadBalanced RestClient.
 * Di test, Eureka dimatikan dan nama journal-service dipetakan ke stub HTTP lokal lewat
 * SimpleDiscoveryClient (spring.cloud.discovery.client.simple.instances). Dilewati bila Docker tidak tersedia.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class ReportServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine3.24");

    static final AtomicBoolean journalUp = new AtomicBoolean(true);
    static final AtomicReference<String> lastAuthorization = new AtomicReference<>();
    static final HttpServer journalStub = startJournalStub();

    static HttpServer startJournalStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/api/v1/ledger/trial-balance", exchange -> {
                lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
                byte[] body = (journalUp.get() ? """
                        {"asOf":"2026-11-30","generatedAt":"2026-12-03T03:00:00Z",
                         "lines":[{"accountCode":"1102","accountName":"Bank","accountType":"ASSET","debit":475000000.00,"credit":0.00},
                                  {"accountCode":"3101","accountName":"Modal Disetor","accountType":"EQUITY","debit":0.00,"credit":475000000.00}],
                         "totalDebit":475000000.00,"totalCredit":475000000.00,"balanced":true,"extraField":"diabaikan"}
                        """ : "{}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(journalUp.get() ? 200 : 503, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopStub() {
        journalStub.stop(0);
    }

    @DynamicPropertySource
    static void journalServiceInstance(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.journal-service[0].uri",
                () -> "http://localhost:" + journalStub.getAddress().getPort());
    }

    @Value("${local.server.port}")
    int port;

    @SuppressWarnings("unchecked")
    ResponseEntity<Map<String, Object>> get(String uri) {
        return RestClient.create("http://localhost:" + port).get().uri(uri)
                .header("Authorization", "Basic ZGVtbzpkZW1vMTIz")
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode())
                        .body((Map<String, Object>) res.bodyTo(Map.class)));
    }

    @Test
    void liveThenSnapshotWhenJournalServiceGoesDown() {
        journalUp.set(true);
        var live = get("/api/v1/reports/trial-balance?asOf=2026-11-30");
        assertThat(live.getStatusCode().value()).isEqualTo(200);
        assertThat(live.getBody()).containsEntry("source", "LIVE").containsEntry("balanced", true);
        assertThat(lastAuthorization.get()).isEqualTo("Basic ZGVtbzpkZW1vMTIz");   // header diteruskan

        journalUp.set(false);
        var snapshot = get("/api/v1/reports/trial-balance?asOf=2026-11-30");
        assertThat(snapshot.getStatusCode().value()).isEqualTo(200);
        assertThat(snapshot.getBody()).containsEntry("source", "SNAPSHOT")
                .containsEntry("lastUpdatedAt", "2026-12-03T03:00:00Z");
        assertThat((java.util.List<?>) snapshot.getBody().get("lines")).hasSize(2);
    }

    @Test
    void unavailableWithoutSnapshotReturns503() {
        journalUp.set(false);
        var res = get("/api/v1/reports/trial-balance?asOf=2025-01-31");

        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(res.getBody()).containsEntry("title", "Journal Service Unavailable");
    }
}
