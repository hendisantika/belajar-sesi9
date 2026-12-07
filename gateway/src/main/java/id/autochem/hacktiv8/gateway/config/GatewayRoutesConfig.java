package id.autochem.hacktiv8.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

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
 * Step 1: route ditulis sebagai kode (Java DSL), alternatif dari YAML.
 */
@Configuration
public class GatewayRoutesConfig {

    public static final String GATEWAY_HEADER = "X-Gateway";

    @Bean
    RouteLocator accountingRoutes(RouteLocatorBuilder routes,
                                  @Value("${gateway.legacy-uri:http://localhost:8000}") String legacyUri) {
        return routes.routes()
                .route("auth", r -> r.path("/api/v1/auth/**")
                        .filters(f -> f.addRequestHeader(GATEWAY_HEADER, "autochem"))
                        .uri("lb://auth-service"))
                .route("journal", r -> r.path("/api/v1/journals/**", "/api/v1/accounts/**", "/api/v1/ledger/**")
                        .filters(f -> f.addRequestHeader(GATEWAY_HEADER, "autochem"))
                        .uri("lb://journal-service"))
                .route("report", r -> r.path("/api/v1/reports/**")
                        .and().method(HttpMethod.GET)                                   // hanya GET
                        .filters(f -> f.addRequestHeader(GATEWAY_HEADER, "autochem"))
                        .uri("lb://report-service"))
                .route("legacy", r -> r.path("/legacy/**")                              // strangler fig
                        .filters(f -> f.rewritePath("/legacy/(?<rest>.*)", "/${rest}"))
                        .uri(legacyUri))
                .build();
    }
}
// Java DSL = alternatif YAML; cocok bila route butuh logika atau tipe yang dicek compiler
