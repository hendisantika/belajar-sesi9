package id.autochem.hacktiv8.report.client;

import java.math.BigDecimal;
import java.time.LocalDate;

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
 * Salinan kontrak buku besar per akun milik journal-service (schema {@code AccountLedgerEntry}).
 */
public record LedgerEntryDto(LocalDate entryDate, String entryNo, String description,
                             BigDecimal debit, BigDecimal credit, BigDecimal balance) {
}
