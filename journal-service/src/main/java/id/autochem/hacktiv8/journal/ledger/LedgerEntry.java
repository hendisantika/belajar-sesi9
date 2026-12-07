package id.autochem.hacktiv8.journal.ledger;

import id.autochem.hacktiv8.journal.account.Account;
import id.autochem.hacktiv8.journal.journal.JournalEntry;
import id.autochem.hacktiv8.journal.journal.JournalLine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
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
 * Baris general ledger (buku besar). Hanya dibuat saat posting dan tidak pernah diubah.
 */
@Entity
@Table(name = "ledger_entry")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id")
    private JournalEntry journalEntry;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_line_id", unique = true)
    private JournalLine journalLine;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal debit;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal credit;

    protected LedgerEntry() {
    }

    public static LedgerEntry from(JournalLine line) {
        var e = new LedgerEntry();
        e.account = line.getAccount();
        e.journalEntry = line.getJournalEntry();
        e.journalLine = line;
        e.entryDate = line.getJournalEntry().getEntryDate();
        e.debit = line.getDebit();
        e.credit = line.getCredit();
        return e;
    }
}
