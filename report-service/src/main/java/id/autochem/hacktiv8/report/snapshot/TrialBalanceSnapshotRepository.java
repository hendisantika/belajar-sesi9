package id.autochem.hacktiv8.report.snapshot;

import id.autochem.hacktiv8.report.client.JournalTrialBalance;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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
 * Read model di report_db. Upsert idempoten per tanggal asOf: menyimpan ulang data yang sama aman.
 */
@Repository
public class TrialBalanceSnapshotRepository {

    private final JdbcClient jdbc;

    public TrialBalanceSnapshotRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void save(JournalTrialBalance tb, Instant fetchedAt) {
        jdbc.sql("""
                        INSERT INTO trial_balance_snapshot
                            (as_of, source_generated_at, fetched_at, total_debit, total_credit, balanced)
                        VALUES (:asOf, :generatedAt, :fetchedAt, :debit, :credit, :balanced)
                        ON CONFLICT (as_of) DO UPDATE SET
                            source_generated_at = EXCLUDED.source_generated_at,
                            fetched_at = EXCLUDED.fetched_at,
                            total_debit = EXCLUDED.total_debit,
                            total_credit = EXCLUDED.total_credit,
                            balanced = EXCLUDED.balanced
                        """)
                .param("asOf", tb.asOf())
                .param("generatedAt", Timestamp.from(tb.generatedAt()))
                .param("fetchedAt", Timestamp.from(fetchedAt))
                .param("debit", tb.totalDebit())
                .param("credit", tb.totalCredit())
                .param("balanced", tb.balanced())
                .update();
        jdbc.sql("DELETE FROM trial_balance_snapshot_line WHERE as_of = :asOf").param("asOf", tb.asOf()).update();
        for (var line : tb.lines()) {
            jdbc.sql("""
                            INSERT INTO trial_balance_snapshot_line
                                (as_of, account_code, account_name, account_type, debit, credit)
                            VALUES (:asOf, :code, :name, :type, :debit, :credit)
                            """)
                    .param("asOf", tb.asOf())
                    .param("code", line.accountCode())
                    .param("name", line.accountName())
                    .param("type", line.accountType())
                    .param("debit", line.debit())
                    .param("credit", line.credit())
                    .update();
        }
    }

    @Transactional(readOnly = true)
    public Optional<JournalTrialBalance> find(LocalDate asOf) {
        List<JournalTrialBalance.Line> lines = jdbc.sql("""
                        SELECT account_code, account_name, account_type, debit, credit
                        FROM trial_balance_snapshot_line WHERE as_of = :asOf ORDER BY account_code
                        """)
                .param("asOf", asOf)
                .query((rs, n) -> new JournalTrialBalance.Line(rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getBigDecimal(4), rs.getBigDecimal(5)))
                .list();
        return jdbc.sql("""
                        SELECT source_generated_at, total_debit, total_credit, balanced
                        FROM trial_balance_snapshot WHERE as_of = :asOf
                        """)
                .param("asOf", asOf)
                .query((rs, n) -> new JournalTrialBalance(asOf, rs.getTimestamp(1).toInstant(), lines,
                        rs.getBigDecimal(2), rs.getBigDecimal(3), rs.getBoolean(4)))
                .optional();
    }
}
