package id.autochem.hacktiv8.journal.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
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
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    /** Total mutasi debit & kredit per akun sampai dengan tanggal tertentu. */
    @Query("""
            select new id.autochem.hacktiv8.journal.ledger.AccountTotals(
                       a.code, a.name, a.type, a.normalBalance, sum(l.debit), sum(l.credit))
            from LedgerEntry l join l.account a
            where l.entryDate <= :asOf
            group by a.code, a.name, a.type, a.normalBalance
            order by a.code
            """)
    List<AccountTotals> totalsAsOf(LocalDate asOf);

    /** Mutasi satu akun sampai dengan tanggal tertentu, urut kronologis. */
    @Query("""
            select new id.autochem.hacktiv8.journal.ledger.LedgerLine(
                       l.entryDate, j.entryNo, j.description, l.debit, l.credit)
            from LedgerEntry l join l.journalEntry j join l.account a
            where a.code = :accountCode and l.entryDate <= :asOf
            order by l.entryDate, l.id
            """)
    List<LedgerLine> linesOf(String accountCode, LocalDate asOf);
}
