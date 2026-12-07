package id.autochem.hacktiv8.gateway.web;

import id.autochem.hacktiv8.gateway.filter.CorrelationIdGlobalFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Map;
import java.util.Set;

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
 * Step 5: saat circuit OPEN, timeout, atau service tidak bisa dihubungi, client menerima 503 dengan format
 * error contract yang sama (RFC 9457 ProblemDetail) sehingga client cukup satu cara menangani error.
 * Bukan data palsu: untuk data keuangan, fallback = error yang jelas.
 */
@RestController
@RequestMapping("/fallback")
class FallbackController {

    private static final Logger log = LoggerFactory.getLogger(FallbackController.class);

    private static final Map<String, String> MESSAGES = Map.of(
            "auth", "Layanan autentikasi sementara tidak tersedia. Silakan coba beberapa saat lagi.",
            "journal", "Layanan jurnal sementara tidak tersedia. Silakan coba beberapa saat lagi.",
            "report", "Layanan laporan sementara tidak tersedia. Silakan coba beberapa saat lagi.");

    @RequestMapping("/{service}")
    Mono<ResponseEntity<ProblemDetail>> fallback(@PathVariable String service, ServerWebExchange exchange) {
        String correlationId = exchange.getRequest().getHeaders().getFirst(CorrelationIdGlobalFilter.HEADER);
        Throwable cause = exchange.getAttribute(ServerWebExchangeUtils.CIRCUITBREAKER_EXECUTION_EXCEPTION_ATTR);
        log.warn("[{}] fallback {}: {}", correlationId, service, cause != null ? cause.toString() : "circuit open");

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                MESSAGES.getOrDefault(service, "Layanan sementara tidak tersedia. Silakan coba beberapa saat lagi."));
        pd.setTitle("Service Unavailable");
        pd.setInstance(originalPath(exchange));
        pd.setProperty("service", service);
        pd.setProperty("correlationId", correlationId);
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(pd));
    }

    /** Path yang diminta client (sebelum forward ke /fallback/...), untuk field "instance" ProblemDetail. */
    private static URI originalPath(ServerWebExchange exchange) {
        Set<URI> original = exchange.getAttributeOrDefault(ServerWebExchangeUtils.GATEWAY_ORIGINAL_REQUEST_URL_ATTR, Set.of());
        return original.stream().findFirst()
                .map(uri -> URI.create(uri.getRawPath()))
                .orElse(URI.create(exchange.getRequest().getPath().value()));
    }
}
// Format sama dengan error contract Sesi 3, sehingga client cukup satu cara menangani error
