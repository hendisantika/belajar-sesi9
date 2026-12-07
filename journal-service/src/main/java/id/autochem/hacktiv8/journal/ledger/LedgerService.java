package id.autochem.hacktiv8.journal.ledger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
@Service
@Transactional(readOnly = true)
public class LedgerService {

    private final LedgerEntryRepository ledger;
    private final Clock clock;

    public LedgerService(LedgerEntryRepository ledger, Clock clock) {
        this.ledger = ledger;
        this.clock = clock;
    }

    public TrialBalance trialBalance(LocalDate asOf) {
        return TrialBalance.of(asOf, clock.instant(), ledger.totalsAsOf(asOf));
    }
}
