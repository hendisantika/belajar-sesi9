package id.autochem.hacktiv8.journal.journal;

import id.autochem.hacktiv8.journal.common.BusinessRuleException;
import id.autochem.hacktiv8.journal.config.PostingProperties;
import id.autochem.hacktiv8.journal.period.PeriodRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Created by IntelliJ IDEA.
 * Project : journal-service
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 08/12/26
 * Time: 04.10
 */
/**
 * Aturan tanggal jurnal: periode harus OPEN dan tidak lebih lama dari
 * {@code accounting.posting.allow-backdate-days} (nilai dari Config Server, bisa di-refresh).
 */
@Component
public class PostingPolicy {

    private final PeriodRepository periods;
    private final PostingProperties properties;
    private final Clock clock;

    public PostingPolicy(PeriodRepository periods, PostingProperties properties, Clock clock) {
        this.periods = periods;
        this.properties = properties;
        this.clock = clock;
    }

    public void check(LocalDate entryDate) {
        LocalDate today = LocalDate.now(clock);
        if (entryDate.isAfter(today)) {
            throw new BusinessRuleException("Tanggal jurnal " + entryDate + " tidak boleh di masa depan");
        }
        int allowed = properties.getAllowBackdateDays();
        LocalDate earliest = today.minusDays(allowed);
        if (entryDate.isBefore(earliest)) {
            throw new BusinessRuleException("Tanggal jurnal " + entryDate + " melewati batas backdate "
                    + allowed + " hari (paling awal " + earliest + ")");
        }
        var period = periods.findContaining(entryDate)
                .orElseThrow(() -> new BusinessRuleException("Periode untuk tanggal " + entryDate + " belum dibuat"));
        if (!period.isOpen()) {
            throw new BusinessRuleException("Periode " + period.getCode() + " sudah ditutup");
        }
    }
}
