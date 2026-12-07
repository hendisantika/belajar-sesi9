package id.autochem.hacktiv8.discovery;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

    @Value("${local.server.port}")
    int port;

    @Test
    void registryEndpointIsUp() {
        String apps = RestClient.create("http://localhost:" + port)
                .get().uri("/eureka/apps")
                .accept(MediaType.APPLICATION_JSON)
                .retrieve().body(String.class);

        assertThat(apps).contains("applications");
    }
}
