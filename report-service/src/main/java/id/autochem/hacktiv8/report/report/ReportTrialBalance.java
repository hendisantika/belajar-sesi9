package id.autochem.hacktiv8.report.report;

import id.autochem.hacktiv8.report.client.JournalTrialBalance;

import java.math.BigDecimal;
import java.time.Instant;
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
 * DTO kontrak report-service (lihat openapi.yml, schema {@code TrialBalanceReport}).
 *
 * @param source        LIVE = baru diambil dari journal-service; SNAPSHOT = salinan terakhir di report_db
 * @param lastUpdatedAt kapan data dihitung oleh journal-service (tampilkan ke user: eventual consistency)
 */
public record ReportTrialBalance(LocalDate asOf, Source source, Instant lastUpdatedAt,
                                 List<JournalTrialBalance.Line> lines,
                                 BigDecimal totalDebit, BigDecimal totalCredit, boolean balanced) {

    public enum Source { LIVE, SNAPSHOT }

    public static ReportTrialBalance of(JournalTrialBalance tb, Source source) {
        return new ReportTrialBalance(tb.asOf(), source, tb.generatedAt(), tb.lines(),
                tb.totalDebit(), tb.totalCredit(), tb.balanced());
    }
}
