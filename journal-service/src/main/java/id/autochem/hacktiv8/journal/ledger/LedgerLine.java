package id.autochem.hacktiv8.journal.ledger;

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
 * Proyeksi query mutasi ledger satu akun (tanpa saldo berjalan).
 */
public record LedgerLine(LocalDate entryDate, String entryNo, String description,
                         BigDecimal debit, BigDecimal credit) {
}
