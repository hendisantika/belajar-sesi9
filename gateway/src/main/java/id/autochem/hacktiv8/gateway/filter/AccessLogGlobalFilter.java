package id.autochem.hacktiv8.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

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
 * Step 3: access log gateway. Kode sebelum chain.filter() = "pre"; di doFinally = "post"
 * (setelah respons dari service, termasuk saat fallback/error).
 * Contoh: [9c1e...] GET /api/v1/reports/trial-balance -> 200 OK via report (35 ms)
 */
@Component
public class AccessLogGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(AccessLogGlobalFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long start = System.currentTimeMillis();                                      // "pre"
        return chain.filter(exchange).doFinally(signal -> {                           // "post"
            Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
            log.info("[{}] {} {} -> {} via {} ({} ms)",
                    exchange.getRequest().getHeaders().getFirst(CorrelationIdGlobalFilter.HEADER),
                    exchange.getRequest().getMethod(), exchange.getRequest().getPath(),
                    exchange.getResponse().getStatusCode(),
                    route != null ? route.getId() : "-",
                    System.currentTimeMillis() - start);
        });
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
