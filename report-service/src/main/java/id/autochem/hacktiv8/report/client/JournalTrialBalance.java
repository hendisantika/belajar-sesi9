package id.autochem.hacktiv8.report.client;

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
 * Salinan DTO kontrak journal-service (schema {@code TrialBalance} di journal-service/openapi.yml).
 * Sengaja TIDAK berbagi library DTO dengan journal-service: konsumen memodelkan kontrak sendiri,
 * field yang tidak dikenal diabaikan agar provider bisa menambah field tanpa merusak konsumen.
 */
public record JournalTrialBalance(LocalDate asOf, Instant generatedAt, List<Line> lines,
                                  BigDecimal totalDebit, BigDecimal totalCredit, boolean balanced) {

    public record Line(String accountCode, String accountName, String accountType,
                       BigDecimal debit, BigDecimal credit) {
    }
}
