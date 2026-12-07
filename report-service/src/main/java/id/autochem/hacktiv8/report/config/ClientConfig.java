package id.autochem.hacktiv8.report.config;

import id.autochem.hacktiv8.report.common.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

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
class ClientConfig {

    @Bean
    @LoadBalanced                                   // nama service -> instance via Eureka
    RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder()
                .requestInterceptor(forwardAuthorization())
                .requestInterceptor(forwardCorrelationId());
    }

    /** Untuk RestClient / HTTP Service Client: teruskan X-Correlation-Id dari MDC ke service berikutnya. */
    static ClientHttpRequestInterceptor forwardCorrelationId() {
        return (request, body, execution) -> {
            String id = MDC.get(CorrelationIdFilter.MDC_KEY);
            if (id != null) {
                request.getHeaders().set(CorrelationIdFilter.HEADER, id);
            }
            return execution.execute(request, body);
        };
    }

    /**
     * Lab: teruskan header Authorization (HTTP Basic) dari request masuk ke journal-service,
     * supaya pemanggilan antar service tetap membawa identitas user. Sesi 10: token relay JWT.
     */
    static ClientHttpRequestInterceptor forwardAuthorization() {
        return (request, body, execution) -> {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest incoming = attrs.getRequest();
                String authorization = incoming.getHeader(HttpHeaders.AUTHORIZATION);
                if (authorization != null && !request.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)) {
                    request.getHeaders().set(HttpHeaders.AUTHORIZATION, authorization);
                }
            }
            return execution.execute(request, body);
        };
    }
}
