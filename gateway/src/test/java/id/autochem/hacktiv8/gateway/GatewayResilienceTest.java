package id.autochem.hacktiv8.gateway;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Created by IntelliJ IDEA.
 * Project : gateway
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 08/12/26
 * Time: 04.10
 */
/**
 * Step 2–6: correlation ID, retry hanya GET, fallback 503 dengan error contract, circuit breaker,
 * security headers, CORS dan batas payload. journal-service = stub yang bisa diatur status responsnya;
 * report-service & auth-service diarahkan ke port yang tidak listen (service mati).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayResilienceTest {

    static final AtomicInteger journalStatus = new AtomicInteger(200);
    static final AtomicInteger journalHits = new AtomicInteger();
    static final AtomicReference<String> lastCorrelationId = new AtomicReference<>();
    static final AtomicReference<String> lastGatewayHeader = new AtomicReference<>();
    static final HttpServer journal = journalStub();
    static final int deadPort = freePort();

    static HttpServer journalStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                journalHits.incrementAndGet();
                lastCorrelationId.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
                lastGatewayHeader.set(exchange.getRequestHeaders().getFirst("X-Gateway"));
                exchange.getRequestBody().readAllBytes();
                byte[] body = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.getResponseHeaders().add("X-Correlation-Id",                 // service juga mengembalikan ID
                        exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
                exchange.sendResponseHeaders(journalStatus.get(), body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Port yang dipastikan tidak dipakai: koneksi ke sini = connection refused (service mati). */
    static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopStub() {
        journal.stop(0);
    }

    @DynamicPropertySource
    static void serviceInstances(DynamicPropertyRegistry registry) {
        String key = "spring.cloud.discovery.client.simple.instances.%s[0].uri";
        registry.add(key.formatted("journal-service"), () -> "http://localhost:" + journal.getAddress().getPort());
        registry.add(key.formatted("report-service"), () -> "http://localhost:" + deadPort);
        registry.add(key.formatted("auth-service"), () -> "http://localhost:" + deadPort);
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    /** JDK HttpClient: tidak me-retry otomatis (Apache HttpClient 5 me-retry 503 sehingga hitungan kacau). */
    RestClient client() {
        return RestClient.builder().requestFactory(new JdkClientHttpRequestFactory())
                .baseUrl("http://localhost:" + port).build();
    }

    @BeforeEach
    void reset() {
        journalStatus.set(200);
        journalHits.set(0);
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    @SuppressWarnings("unchecked")
    ResponseEntity<Map<String, Object>> exchange(String method, String path, HttpHeaders headers, String body) {
        var spec = client().method(org.springframework.http.HttpMethod.valueOf(method)).uri(path)
                .headers(h -> h.addAll(headers));
        if (body != null) {
            spec = spec.header("Content-Type", "application/json").body(body);
        }
        return spec.exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).headers(res.getHeaders())
                .body(res.getHeaders().getContentLength() == 0 ? null : (Map<String, Object>) res.bodyTo(Map.class)));
    }

    @Test
    void correlationIdIsGeneratedForwardedAndReturned() {
        var res = exchange("GET", "/api/v1/accounts", new HttpHeaders(), null);

        String id = res.getHeaders().getFirst("X-Correlation-Id");
        assertThat(id).isNotBlank();
        assertThat(res.getHeaders().get("X-Correlation-Id")).hasSize(1);           // tidak dobel
        assertThat(lastCorrelationId.get()).isEqualTo(id);          // service tujuan menerima ID yang sama
        assertThat(lastGatewayHeader.get()).isEqualTo("autochem");  // AddRequestHeader dari Java DSL
    }

    @Test
    void validCorrelationIdFromClientIsKeptAndInvalidOneIsReplaced() {
        var headers = new HttpHeaders();
        headers.set("X-Correlation-Id", "demo-123");
        assertThat(exchange("GET", "/api/v1/accounts", headers, null).getHeaders().getFirst("X-Correlation-Id"))
                .isEqualTo("demo-123");

        headers.set("X-Correlation-Id", "<script>alert(1)</script>");
        String replaced = exchange("GET", "/api/v1/accounts", headers, null).getHeaders().getFirst("X-Correlation-Id");
        assertThat(replaced).isNotEqualTo("<script>alert(1)</script>").matches("[0-9a-f-]{36}");
    }

    @Test
    void getIsRetriedOn502ButPostIsNot() {
        journalStatus.set(502);

        exchange("GET", "/api/v1/ledger/trial-balance?asOf=2026-11-30", new HttpHeaders(), null);
        assertThat(journalHits.get()).isEqualTo(3);                  // 1 percobaan + 2 retry

        journalHits.set(0);
        exchange("POST", "/api/v1/journals/77/post", new HttpHeaders(), "{}");
        assertThat(journalHits.get()).isEqualTo(1);                  // POST tidak pernah diulang gateway
    }

    @Test
    void serviceUnavailableFromServiceIsNotRetriedToAvoidRetryAmplification() {
        journalStatus.set(503);

        var res = exchange("GET", "/api/v1/ledger/trial-balance?asOf=2026-11-30", new HttpHeaders(), null);

        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(journalHits.get()).isEqualTo(1);
    }

    @Test
    void downstreamUnavailableReturns503ProblemDetailWithCorrelationId() {
        var headers = new HttpHeaders();
        headers.set("X-Correlation-Id", "trace-report-down");

        var res = exchange("GET", "/api/v1/reports/trial-balance?asOf=2026-11-30", headers, null);

        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(res.getHeaders().getContentType().toString()).contains("application/problem+json");
        assertThat(res.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("trace-report-down");
        assertThat(res.getBody())
                .containsEntry("title", "Service Unavailable")
                .containsEntry("status", 503)
                .containsEntry("service", "report")
                .containsEntry("correlationId", "trace-report-down")
                .containsEntry("instance", "/api/v1/reports/trial-balance");             // path asli, bukan /fallback
        assertThat(res.getBody().get("detail").toString()).startsWith("Layanan laporan sementara tidak tersedia");
    }

    @Test
    void circuitOpensAfterRepeatedFailuresAndFailsFast() {
        for (int i = 0; i < 5; i++) {
            exchange("GET", "/api/v1/auth/me", new HttpHeaders(), null);
        }
        assertThat(circuitBreakers.circuitBreaker("authCB").getState()).isEqualTo(CircuitBreaker.State.OPEN);

        var res = exchange("GET", "/api/v1/auth/me", new HttpHeaders(), null);
        assertThat(res.getStatusCode().value()).isEqualTo(503);
        assertThat(res.getBody()).containsEntry("service", "auth");

        String circuits = client().get().uri("/actuator/circuitbreakers").retrieve().body(String.class);
        assertThat(circuits).contains("\"authCB\"").contains("OPEN");
    }

    @Test
    void reportRouteAcceptsGetOnly() {
        var res = exchange("POST", "/api/v1/reports/trial-balance", new HttpHeaders(), "{}");
        assertThat(res.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void securityHeadersAreAddedToEveryRoute() {
        var res = exchange("GET", "/api/v1/accounts", new HttpHeaders(), null);

        assertThat(res.getHeaders().getFirst("X-Frame-Options")).isEqualTo("DENY");
        assertThat(res.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(res.getHeaders().getFirst("Strict-Transport-Security")).isNotBlank();
    }

    @Test
    void corsPreflightIsAnsweredByGateway() {
        var headers = new HttpHeaders();
        headers.set("Origin", "http://localhost:3000");
        headers.set("Access-Control-Request-Method", "POST");
        headers.set("Access-Control-Request-Headers", "Idempotency-Key, Content-Type");

        var allowed = exchange("OPTIONS", "/api/v1/journals", headers, null);
        assertThat(allowed.getStatusCode().value()).isEqualTo(200);
        assertThat(allowed.getHeaders().getFirst("Access-Control-Allow-Origin")).isEqualTo("http://localhost:3000");

        headers.set("Origin", "http://evil.example");
        assertThat(exchange("OPTIONS", "/api/v1/journals", headers, null).getStatusCode().value()).isEqualTo(403);
    }

    @Test
    void payloadLargerThan2MbIsRejected() {
        String big = "{\"x\":\"" + "a".repeat(2 * 1024 * 1024 + 10) + "\"}";

        var res = exchange("POST", "/api/v1/journals", new HttpHeaders(), big);

        assertThat(res.getStatusCode().value()).isEqualTo(413);
        assertThat(journalHits.get()).isZero();
    }
}
