package id.autochem.hacktiv8.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Memastikan config-server membaca folder config-repo (working directory test = folder module).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServerApplicationTests {

    @Value("${local.server.port}")
    int port;

    @Test
    @SuppressWarnings("unchecked")
    void servesJournalServiceConfigFromConfigRepo() {
        Map<String, Object> env = RestClient.create("http://localhost:" + port)
                .get().uri("/journal-service/default")
                .retrieve().body(Map.class);

        assertThat(env).containsEntry("name", "journal-service");
        var sources = (java.util.List<Map<String, Object>>) env.get("propertySources");
        assertThat(sources).extracting(s -> (String) s.get("name"))
                .anySatisfy(n -> assertThat(n).endsWith("journal-service.yml"))
                .anySatisfy(n -> assertThat(n).endsWith("application.yml"));
    }
}
