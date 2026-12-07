package id.autochem.hacktiv8.report.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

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
/**
 * Step 7: HTTP client deklaratif (OpenFeign). Tanpa {@code url}: nama service dicari lewat Eureka +
 * client-side load balancing. Timeout & error decoder diatur per client di application.yml (Step 8),
 * circuit breaker aktif lewat {@code spring.cloud.openfeign.circuitbreaker.enabled=true}.
 */
@FeignClient(name = "journal-service", fallbackFactory = JournalClientFallback.class)
public interface JournalClient {

    @GetMapping("/api/v1/ledger/trial-balance")
    JournalTrialBalance trialBalance(@RequestParam("asOf") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf);
}
