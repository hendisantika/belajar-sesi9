package id.autochem.hacktiv8.journal.journal;

import id.autochem.hacktiv8.journal.account.AccountService;
import id.autochem.hacktiv8.journal.common.NotFoundException;
import id.autochem.hacktiv8.journal.common.PageResponse;
import id.autochem.hacktiv8.journal.idempotency.IdempotencyService;
import id.autochem.hacktiv8.journal.idempotency.IdempotentResult;
import id.autochem.hacktiv8.journal.journal.JournalDtos.CreateJournalRequest;
import id.autochem.hacktiv8.journal.journal.JournalDtos.JournalResponse;
import id.autochem.hacktiv8.journal.journal.JournalDtos.JournalSummary;
import id.autochem.hacktiv8.journal.ledger.LedgerEntry;
import id.autochem.hacktiv8.journal.ledger.LedgerEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(JournalService.class);

    private final JournalEntryRepository journals;
    private final LedgerEntryRepository ledger;
    private final AccountService accounts;
    private final PostingPolicy policy;
    private final IdempotencyService idempotency;

    public JournalService(JournalEntryRepository journals, LedgerEntryRepository ledger,
                          AccountService accounts, PostingPolicy policy, IdempotencyService idempotency) {
        this.journals = journals;
        this.ledger = ledger;
        this.accounts = accounts;
        this.policy = policy;
        this.idempotency = idempotency;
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

    /** Pembuatan jurnal dengan Idempotency-Key: request yang sama dua kali tetap membuat SATU jurnal. */
    @Transactional
    public IdempotentResult<JournalResponse> create(CreateJournalRequest request, String idempotencyKey) {
        return idempotency.execute(idempotencyKey, "POST /api/v1/journals", request, 201,
                JournalResponse.class, () -> create(request));
    }

    /**
     * Posting dengan Idempotency-Key: posting ganda (retry client, klik dua kali, timeout di gateway)
     * mengembalikan respons yang sama dan ledger tetap SATU mutasi.
     */
    @Transactional
    public IdempotentResult<JournalResponse> post(Long id, String idempotencyKey) {
        return idempotency.execute(idempotencyKey, "POST /api/v1/journals/" + id + "/post", null, 200,
                JournalResponse.class, () -> post(id));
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
        log.info("Jurnal {} diposting: {} baris ledger", entry.getEntryNo(), entry.getLines().size());
        return JournalResponse.from(entry);
    }

    private JournalEntry find(Long id) {
        return journals.findWithLinesById(id)
                .orElseThrow(() -> new NotFoundException("Jurnal " + id + " tidak ditemukan"));
    }
}
