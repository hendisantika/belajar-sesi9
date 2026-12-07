package id.autochem.hacktiv8.report;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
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
 * report-service -> journal-service lewat OpenFeign (trial balance) dan HTTP Service Client (buku besar).
 * Eureka dimatikan; nama journal-service dipetakan ke stub HTTP lokal lewat SimpleDiscoveryClient.
 * Status respons stub bisa diatur per test untuk menguji fallback, error decoder, retry & circuit breaker.
 * Dilewati bila Docker tidak tersedia.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class ReportServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine3.24");

    static final String TRIAL_BALANCE = """
            {"asOf":"2026-11-30","generatedAt":"2026-12-03T03:00:00Z",
             "lines":[{"accountCode":"1102","accountName":"Bank","accountType":"ASSET","debit":475000000.00,"credit":0.00},
                      {"accountCode":"3101","accountName":"Modal Disetor","accountType":"EQUITY","debit":0.00,"credit":475000000.00}],
             "totalDebit":475000000.00,"totalCredit":475000000.00,"balanced":true,"extraField":"diabaikan"}
            """;
    static final String LEDGER = """
            [{"entryDate":"2026-11-02","entryNo":"JV-2026-0001","description":"Setoran modal","debit":500000000.00,"credit":0.00,"balance":500000000.00},
             {"entryDate":"2026-11-25","entryNo":"JV-2026-0005","description":"Gaji","debit":0.00,"credit":25000000.00,"balance":475000000.00}]
            """;

    /** Antrian status untuk endpoint stub; bila kosong -> 200. */
    static final Queue<Integer> trialBalanceStatuses = new ConcurrentLinkedQueue<>();
    static final AtomicInteger trialBalanceDefault = new AtomicInteger(200);
    static final Queue<Integer> ledgerStatuses = new ConcurrentLinkedQueue<>();
    static final AtomicInteger ledgerDefault = new AtomicInteger(200);
    static final AtomicInteger trialBalanceHits = new AtomicInteger();
    static final AtomicInteger ledgerHits = new AtomicInteger();
    static final AtomicReference<String> lastAuthorization = new AtomicReference<>();
    static final AtomicReference<String> lastCorrelationId = new AtomicReference<>();
    static final AtomicReference<String> lastQuery = new AtomicReference<>();
    static final HttpServer journalStub = startJournalStub();

    static HttpServer startJournalStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/api/v1/ledger/", exchange -> {
                lastAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
                lastCorrelationId.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
                lastQuery.set(exchange.getRequestURI().getQuery());
                if (exchange.getRequestURI().getPath().endsWith("/trial-balance")) {
                    trialBalanceHits.incrementAndGet();
                    respond(exchange, next(trialBalanceStatuses, trialBalanceDefault), TRIAL_BALANCE);
                } else {
                    ledgerHits.incrementAndGet();
                    respond(exchange, next(ledgerStatuses, ledgerDefault), LEDGER);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static int next(Queue<Integer> queue, AtomicInteger fallback) {
        Integer status = queue.poll();
        return status != null ? status : fallback.get();
    }

    static void respond(HttpExchange exchange, int status, String okBody) throws IOException {
        byte[] body = (status == 200 ? okBody
                : "{\"title\":\"error\",\"status\":" + status + "}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", status == 200 ? "application/json" : "application/problem+json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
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

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    @BeforeEach
    void reset() {
        trialBalanceStatuses.clear();
        ledgerStatuses.clear();
        trialBalanceDefault.set(200);
        ledgerDefault.set(200);
        trialBalanceHits.set(0);
        ledgerHits.set(0);
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    @SuppressWarnings("unchecked")
    ResponseEntity<Map<String, Object>> get(String uri, String correlationId) {
        return RestClient.builder().requestFactory(new JdkClientHttpRequestFactory()).build()
                .get().uri("http://localhost:" + port + uri)
                .header("Authorization", "Basic ZGVtbzpkZW1vMTIz")
                .header("X-Correlation-Id", correlationId)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).headers(res.getHeaders())
                        .body((Map<String, Object>) res.bodyTo(Map.class)));
    }

    @Test
    void liveThenSnapshotWhenJournalServiceGoesDown() {
        var live = get("/api/v1/reports/trial-balance?asOf=2026-11-30", "trace-live");
        assertThat(live.getStatusCode().value()).isEqualTo(200);
        assertThat(live.getBody()).containsEntry("source", "LIVE").containsEntry("balanced", true);
        assertThat(lastAuthorization.get()).isEqualTo("Basic ZGVtbzpkZW1vMTIz");   // header diteruskan Feign
        assertThat(lastCorrelationId.get()).isEqualTo("trace-live");                // correlation ID diteruskan Feign
        assertThat(lastQuery.get()).isEqualTo("asOf=2026-11-30");                   // format ISO
        assertThat(live.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("trace-live");

        trialBalanceDefault.set(503);
        var snapshot = get("/api/v1/reports/trial-balance?asOf=2026-11-30", "trace-snapshot");
        assertThat(snapshot.getStatusCode().value()).isEqualTo(200);
        assertThat(snapshot.getBody()).containsEntry("source", "SNAPSHOT")
                .containsEntry("lastUpdatedAt", "2026-12-03T03:00:00Z");
        assertThat((List<?>) snapshot.getBody().get("lines")).hasSize(2);
    }

    @Test
    void unavailableWithoutSnapshotReturns503ErrorContract() {
        trialBalanceDefault.set(503);

        var res = get("/api/v1/reports/trial-balance?asOf=2025-01-31", "trace-503");

        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(res.getBody()).containsEntry("title", "Service Unavailable")
                .containsEntry("correlationId", "trace-503");
    }

    @Test
    void clientErrorIsTranslatedByErrorDecoderNotMaskedBySnapshot() {
        trialBalanceDefault.set(400);

        var res = get("/api/v1/reports/trial-balance?asOf=2026-11-30", "trace-400");

        assertThat(res.getStatusCode().value()).isEqualTo(400);
        assertThat(res.getBody()).containsEntry("detail", "Permintaan ke journal-service tidak valid");
    }

    @Test
    void feignCircuitOpensAfterRepeatedFailuresAndStopsCallingJournal() {
        trialBalanceDefault.set(503);
        for (int i = 0; i < 5; i++) {
            get("/api/v1/reports/trial-balance?asOf=2024-01-31", "trace-cb-" + i);
        }
        assertThat(trialBalanceHits.get()).isEqualTo(5);

        var res = get("/api/v1/reports/trial-balance?asOf=2024-01-31", "trace-cb-open");

        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(trialBalanceHits.get()).isEqualTo(5);                            // gagal cepat, tanpa panggilan
        assertThat(circuitBreakers.getAllCircuitBreakers())
                .anySatisfy(cb -> assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN));
    }

    @Test
    @SuppressWarnings("unchecked")
    void ledgerViaHttpServiceClientRetriesTransientFailure() {
        ledgerStatuses.add(503);                                                     // gagal sekali, lalu sukses

        var res = get("/api/v1/reports/ledger/1102?asOf=2026-11-30", "trace-ledger");

        assertThat(res.getStatusCode().value()).isEqualTo(200);
        assertThat(ledgerHits.get()).isEqualTo(2);
        assertThat(lastCorrelationId.get()).isEqualTo("trace-ledger");              // correlation ID via RestClient
        assertThat((List<Map<String, Object>>) res.getBody().get("entries")).hasSize(2);
        assertThat(new BigDecimal(res.getBody().get("endingBalance").toString())).isEqualByComparingTo("475000000");
    }

    @Test
    void ledgerNotFoundIsNotRetriedAndPropagatedAs404() {
        ledgerDefault.set(404);

        var res = get("/api/v1/reports/ledger/9999?asOf=2026-11-30", "trace-404");

        assertThat(res.getStatusCode().value()).isEqualTo(404);
        assertThat(ledgerHits.get()).isEqualTo(1);                                  // 4xx tidak di-retry
        assertThat(res.getBody()).containsEntry("title", "Not Found");
    }

    @Test
    void ledgerDownIsRetriedThenReturns503Fallback() {
        ledgerDefault.set(503);

        var res = get("/api/v1/reports/ledger/1102?asOf=2026-11-30", "trace-ledger-down");

        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(ledgerHits.get()).isEqualTo(3);                                  // max-attempts: 3
        assertThat(res.getBody()).containsEntry("detail", "Data buku besar sementara tidak tersedia")
                .containsEntry("correlationId", "trace-ledger-down");
    }
}
