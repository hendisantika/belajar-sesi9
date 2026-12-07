package id.autochem.hacktiv8.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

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
 * Setiap path diteruskan ke service yang benar lewat lb://nama-service.
 * Eureka dimatikan; nama service dipetakan ke stub HTTP lokal lewat SimpleDiscoveryClient.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayRoutingTest {

    static final HttpServer auth = stub("auth-service");
    static final HttpServer journal = stub("journal-service");
    static final HttpServer report = stub("report-service");

    /** Stub yang menjawab "nama-service path authorization" untuk semua path. */
    static HttpServer stub(String name) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String body = name + " " + exchange.getRequestURI() + " "
                        + exchange.getRequestHeaders().getFirst("Authorization");
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopStubs() {
        auth.stop(0);
        journal.stop(0);
        report.stop(0);
    }

    @DynamicPropertySource
    static void serviceInstances(DynamicPropertyRegistry registry) {
        String key = "spring.cloud.discovery.client.simple.instances.%s[0].uri";
        registry.add(key.formatted("auth-service"), () -> "http://localhost:" + auth.getAddress().getPort());
        registry.add(key.formatted("journal-service"), () -> "http://localhost:" + journal.getAddress().getPort());
        registry.add(key.formatted("report-service"), () -> "http://localhost:" + report.getAddress().getPort());
    }

    @Value("${local.server.port}")
    int port;

    @ParameterizedTest
    @CsvSource({
            "/api/v1/auth/me, auth-service",
            "/api/v1/accounts?size=5, journal-service",
            "/api/v1/journals/1, journal-service",
            "/api/v1/ledger/trial-balance?asOf=2026-11-30, journal-service",
            "/api/v1/reports/trial-balance?asOf=2026-11-30, report-service"
    })
    void routesPathToOwningService(String path, String expectedService) {
        ResponseEntity<String> res = RestClient.create("http://localhost:" + port)
                .get().uri(path)
                .header("Authorization", "Basic YnVkaTpzZWNyZXQ=")
                .retrieve().toEntity(String.class);

        assertThat(res.getBody()).isEqualTo(expectedService + " " + path + " Basic YnVkaTpzZWNyZXQ=");
    }

    @ParameterizedTest
    @CsvSource({"auth-service", "journal-service", "report-service"})
    void openApiContractIsFetchedFromOwningService(String service) {
        String body = RestClient.create("http://localhost:" + port)
                .get().uri("/" + service + "/openapi.yml")
                .retrieve().body(String.class);

        assertThat(body).startsWith(service + " /openapi.yml ");
    }

    @Test
    void centralSwaggerUiListsAllServiceContracts() {
        RestClient client = RestClient.create("http://localhost:" + port);

        int uiStatus = client.get().uri("/swagger-ui/index.html")
                .exchange((req, res) -> res.getStatusCode().value());
        String config = client.get().uri("/v3/api-docs/swagger-config")
                .retrieve().body(String.class);

        assertThat(uiStatus).isEqualTo(200);
        assertThat(config).contains(
                "/auth-service/openapi.yml",
                "/journal-service/openapi.yml",
                "/report-service/openapi.yml");
    }

    @Test
    void swaggerUiRouteServesSwaggerUi() {
        // /swagger-ui di-redirect ke /swagger-ui/index.html (redirect diikuti oleh client)
        ResponseEntity<String> res = RestClient.create("http://localhost:" + port)
                .get().uri("/swagger-ui")
                .retrieve().toEntity(String.class);

        assertThat(res.getStatusCode().value()).isEqualTo(200);
        assertThat(res.getBody()).contains("swagger-ui");
    }

    @Test
    void unknownPathIsNotRouted() {
        int status = RestClient.create("http://localhost:" + port)
                .get().uri("/api/v1/unknown")
                .exchange((req, res) -> res.getStatusCode().value());

        assertThat(status).isEqualTo(404);
    }
}
