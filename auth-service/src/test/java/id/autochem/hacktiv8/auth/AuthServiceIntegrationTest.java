package id.autochem.hacktiv8.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Created by IntelliJ IDEA.
 * Project : auth-service
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 08/12/26
 * Time: 04.10
 */
/**
 * Integration test end-to-end: Flyway (users & authorities) + JdbcUserDetailsManager + HTTP Basic.
 * Dilewati otomatis bila Docker tidak tersedia.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class AuthServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine3.24");

    @Value("${local.server.port}")
    int port;

    RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    @SuppressWarnings("unchecked")
    void labUserCanCallMe() {
        Map<String, Object> me = client().get().uri("/api/v1/auth/me")
                .headers(h -> h.setBasicAuth("budi", "secret"))
                .retrieve().body(Map.class);

        assertThat(me).containsEntry("username", "budi");
        assertThat((Iterable<String>) me.get("roles")).containsExactly("ROLE_ACCOUNTANT");
    }

    @Test
    void wrongPasswordIsRejected() {
        HttpStatusCode status = client().get().uri("/api/v1/auth/me")
                .headers(h -> h.setBasicAuth("sari", "salah"))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status.value()).isEqualTo(401);
    }

    @Test
    void healthAndContractArePublic() {
        assertThat(client().get().uri("/actuator/health").retrieve().toBodilessEntity()
                .getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(client().get().uri("/openapi.yml").retrieve().body(String.class))
                .contains("/api/v1/auth/me");
    }
}
