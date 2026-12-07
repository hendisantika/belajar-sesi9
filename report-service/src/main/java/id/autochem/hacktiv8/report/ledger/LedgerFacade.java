package id.autochem.hacktiv8.report.ledger;

import id.autochem.hacktiv8.report.client.LedgerClient;
import id.autochem.hacktiv8.report.client.LedgerEntryDto;
import id.autochem.hacktiv8.report.common.BadRequestException;
import id.autochem.hacktiv8.report.common.BusinessConflictException;
import id.autochem.hacktiv8.report.common.NotFoundException;
import id.autochem.hacktiv8.report.common.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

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
 * Resilience4j berbasis anotasi di atas HTTP Service Client. Urutan aspect: Retry( CircuitBreaker( panggilan ) ).
 * GET buku besar aman diulang (idempotent); error 4xx tidak di-retry & tidak dihitung gagal (ignore-exceptions).
 */
@Component
public class LedgerFacade {

    private static final Logger log = LoggerFactory.getLogger(LedgerFacade.class);

    private final LedgerClient journalClient;

    public LedgerFacade(LedgerClient journalClient) {
        this.journalClient = journalClient;
    }

    @CircuitBreaker(name = "journal", fallbackMethod = "fallback")
    @Retry(name = "journal")
    public List<LedgerEntryDto> ledger(String accountCode, LocalDate asOf) {
        log.info("Ambil buku besar {} per {} dari journal-service", accountCode, asOf);
        return journalClient.ledger(accountCode, asOf);
    }

    /** Fallback: error yang jelas (503), bukan data palsu, karena ini data keuangan. */
    private List<LedgerEntryDto> fallback(String accountCode, LocalDate asOf, Throwable t) {
        if (t instanceof BadRequestException || t instanceof NotFoundException || t instanceof BusinessConflictException) {
            throw (RuntimeException) t;                                  // 4xx diteruskan apa adanya
        }
        log.warn("Buku besar {} gagal diambil: {}", accountCode, t.toString());
        throw new ServiceUnavailableException("Data buku besar sementara tidak tersedia");
    }
}
