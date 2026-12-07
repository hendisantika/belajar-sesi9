package id.autochem.hacktiv8.report.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Duration;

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
@Configuration
class HttpClientConfig {

    /**
     * Implementasi {@link LedgerClient}. Builder @LoadBalanced (nama service -> instance via Eureka) di-clone
     * agar bean builder bersama tidak ikut berubah. Timeout wajib diatur di request factory.
     */
    @Bean
    LedgerClient ledgerClient(@LoadBalanced RestClient.Builder builder,
                              @Value("${report.journal-service.base-url:http://journal-service}") String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));                    // timeout wajib
        factory.setReadTimeout(Duration.ofSeconds(5));
        RestClient rc = builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultStatusHandler(HttpStatusCode::is4xxClientError, (req, res) -> {   // 4xx -> exception domain
                    int status = res.getStatusCode().value();
                    throw JournalErrors.toDomainException(status)
                            .orElseGet(() -> new IllegalStateException("journal-service menjawab " + status));
                })
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(rc))
                .build().createClient(LedgerClient.class);
    }
}
