package id.autochem.hacktiv8.journal.journal;

import id.autochem.hacktiv8.journal.account.Account;
import id.autochem.hacktiv8.journal.common.BusinessRuleException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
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
/**
 * Aggregate root jurnal umum. Invariant: minimal 2 baris dan total debit = total kredit.
 */
@Entity
@Table(name = "journal_entry")
public class JournalEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_no", nullable = false, unique = true, length = 30)
    private String entryNo;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private JournalStatus status = JournalStatus.DRAFT;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "posted_at")
    private Instant postedAt;

    @OneToMany(mappedBy = "journalEntry", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo")
    private List<JournalLine> lines = new ArrayList<>();

    protected JournalEntry() {
    }

    public JournalEntry(String entryNo, LocalDate entryDate, String description) {
        this.entryNo = entryNo;
        this.entryDate = entryDate;
        this.description = description;
    }

    public void addLine(Account account, BigDecimal debit, BigDecimal credit, String memo) {
        BigDecimal d = debit == null ? BigDecimal.ZERO : debit;
        BigDecimal c = credit == null ? BigDecimal.ZERO : credit;
        if (d.signum() < 0 || c.signum() < 0) {
            throw new BusinessRuleException("Nilai debit/kredit tidak boleh negatif");
        }
        if ((d.signum() > 0) == (c.signum() > 0)) {
            throw new BusinessRuleException("Setiap baris harus berisi debit ATAU kredit (akun " + account.getCode() + ")");
        }
        if (!account.isActive()) {
            throw new BusinessRuleException("Akun " + account.getCode() + " tidak aktif");
        }
        lines.add(new JournalLine(this, lines.size() + 1, account, d, c, memo));
    }

    /** Validasi invariant aggregate; dipanggil sebelum disimpan & sebelum posting. */
    public void assertBalanced() {
        if (lines.size() < 2) {
            throw new BusinessRuleException("Jurnal minimal memiliki 2 baris");
        }
        if (totalDebit().compareTo(totalCredit()) != 0) {
            throw new BusinessRuleException("Jurnal tidak balance: debit " + totalDebit()
                    + " != kredit " + totalCredit());
        }
    }

    public void markPosted() {
        if (status == JournalStatus.POSTED) {
            throw new BusinessRuleException("Jurnal " + entryNo + " sudah diposting");
        }
        assertBalanced();
        status = JournalStatus.POSTED;
        postedAt = Instant.now();
    }

    public BigDecimal totalDebit() {
        return lines.stream().map(JournalLine::getDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalCredit() {
        return lines.stream().map(JournalLine::getCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long getId() {
        return id;
    }

    public String getEntryNo() {
        return entryNo;
    }

    public LocalDate getEntryDate() {
        return entryDate;
    }

    public String getDescription() {
        return description;
    }

    public JournalStatus getStatus() {
        return status;
    }

    public Instant getPostedAt() {
        return postedAt;
    }

    public List<JournalLine> getLines() {
        return Collections.unmodifiableList(lines);
    }
}
