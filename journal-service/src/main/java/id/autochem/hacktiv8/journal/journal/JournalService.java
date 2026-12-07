package id.autochem.hacktiv8.journal.journal;

import id.autochem.hacktiv8.journal.account.AccountService;
import id.autochem.hacktiv8.journal.common.NotFoundException;
import id.autochem.hacktiv8.journal.common.PageResponse;
import id.autochem.hacktiv8.journal.journal.JournalDtos.CreateJournalRequest;
import id.autochem.hacktiv8.journal.journal.JournalDtos.JournalResponse;
import id.autochem.hacktiv8.journal.journal.JournalDtos.JournalSummary;
import id.autochem.hacktiv8.journal.ledger.LedgerEntry;
import id.autochem.hacktiv8.journal.ledger.LedgerEntryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
public class JournalService {

    private final JournalEntryRepository journals;
    private final LedgerEntryRepository ledger;
    private final AccountService accounts;
    private final PostingPolicy policy;

    public JournalService(JournalEntryRepository journals, LedgerEntryRepository ledger,
                          AccountService accounts, PostingPolicy policy) {
        this.journals = journals;
        this.ledger = ledger;
        this.accounts = accounts;
        this.policy = policy;
    }

    public PageResponse<JournalSummary> list(int page, int size) {
        var sort = Sort.by(Sort.Order.desc("entryDate"), Sort.Order.desc("id"));
        return PageResponse.of(journals.findAll(PageRequest.of(page, size, sort)).map(JournalSummary::from));
    }

    public JournalResponse get(Long id) {
        return JournalResponse.from(find(id));
    }

    /** Membuat jurnal DRAFT. Belum memengaruhi ledger sampai diposting. */
    @Transactional
    public JournalResponse create(CreateJournalRequest request) {
        policy.check(request.entryDate());
        String entryNo = "JV-%d-%04d".formatted(request.entryDate().getYear(), journals.nextEntrySequence());
        var entry = new JournalEntry(entryNo, request.entryDate(), request.description());
        request.lines().forEach(l -> entry.addLine(accounts.findByCode(l.accountCode()), l.debit(), l.credit(), l.memo()));
        entry.assertBalanced();
        return JournalResponse.from(journals.save(entry));
    }

    /**
     * Posting: status POSTED + tulis ledger_entry dalam SATU transaksi lokal (ACID di dalam service).
     * Sinkronisasi ke report-service terjadi terpisah (eventual consistency).
     */
    @Transactional
    public JournalResponse post(Long id) {
        var entry = find(id);
        policy.check(entry.getEntryDate());
        entry.markPosted();
        entry.getLines().forEach(line -> ledger.save(LedgerEntry.from(line)));
        return JournalResponse.from(entry);
    }

    private JournalEntry find(Long id) {
        return journals.findWithLinesById(id)
                .orElseThrow(() -> new NotFoundException("Jurnal " + id + " tidak ditemukan"));
    }
}
