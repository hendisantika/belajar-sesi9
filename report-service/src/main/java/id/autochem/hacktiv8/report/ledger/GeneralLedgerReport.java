package id.autochem.hacktiv8.report.ledger;

import id.autochem.hacktiv8.report.client.LedgerEntryDto;

import java.math.BigDecimal;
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
 * DTO kontrak report-service untuk buku besar per akun (schema {@code GeneralLedgerReport}).
 */
public record GeneralLedgerReport(String accountCode, LocalDate asOf, List<LedgerEntryDto> entries,
                                  BigDecimal totalDebit, BigDecimal totalCredit, BigDecimal endingBalance) {

    public static GeneralLedgerReport of(String accountCode, LocalDate asOf, List<LedgerEntryDto> entries) {
        BigDecimal debit = entries.stream().map(LedgerEntryDto::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = entries.stream().map(LedgerEntryDto::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal ending = entries.isEmpty() ? BigDecimal.ZERO : entries.getLast().balance();
        return new GeneralLedgerReport(accountCode, asOf, entries, debit, credit, ending);
    }
}
