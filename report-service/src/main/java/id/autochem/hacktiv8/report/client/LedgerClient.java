package id.autochem.hacktiv8.report.client;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.time.LocalDate;
import java.util.List;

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
 * Spring HTTP Service Client (Spring Framework 6.1+): client deklaratif bawaan Spring, tanpa dependency
 * Spring Cloud tambahan; arah pengembangan untuk service baru. Bandingkan dengan {@link JournalClient} (OpenFeign).
 * Implementasi dibuat di {@code HttpClientConfig}, dilindungi {@code @CircuitBreaker}/{@code @Retry} di LedgerFacade.
 */
@HttpExchange("/api/v1/ledger")
public interface LedgerClient {

    @GetExchange("/{accountCode}")
    List<LedgerEntryDto> ledger(@PathVariable String accountCode,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf);
}
