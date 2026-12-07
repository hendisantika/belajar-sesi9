package id.autochem.hacktiv8.journal.ledger;

import id.autochem.hacktiv8.journal.account.Account;
import id.autochem.hacktiv8.journal.account.AccountService;
import id.autochem.hacktiv8.journal.account.NormalBalance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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

    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);

    private final LedgerEntryRepository ledger;
    private final AccountService accounts;
    private final Clock clock;

    public LedgerService(LedgerEntryRepository ledger, AccountService accounts, Clock clock) {
        this.ledger = ledger;
        this.accounts = accounts;
        this.clock = clock;
    }

    public TrialBalance trialBalance(LocalDate asOf) {
        TrialBalance tb = TrialBalance.of(asOf, clock.instant(), ledger.totalsAsOf(asOf));
        log.info("Neraca saldo per {} dihitung: {} akun, balanced={}", asOf, tb.lines().size(), tb.balanced());
        return tb;
    }

    /**
     * Buku besar satu akun. Saldo berjalan mengikuti saldo normal: akun DEBIT (aset, beban) bertambah
     * di debit, akun KREDIT (kewajiban, ekuitas, pendapatan) bertambah di kredit. Akun tidak dikenal -> 404.
     */
    public List<AccountLedgerEntry> accountLedger(String accountCode, LocalDate asOf) {
        Account account = accounts.findByCode(accountCode);
        boolean debitNormal = account.getNormalBalance() == NormalBalance.DEBIT;
        List<AccountLedgerEntry> result = new ArrayList<>();
        BigDecimal balance = BigDecimal.ZERO.setScale(2);
        for (LedgerLine l : ledger.linesOf(accountCode, asOf)) {
            BigDecimal movement = l.debit().subtract(l.credit());
            balance = balance.add(debitNormal ? movement : movement.negate());
            result.add(new AccountLedgerEntry(l.entryDate(), l.entryNo(), l.description(), l.debit(), l.credit(), balance));
        }
        return result;
    }
}
