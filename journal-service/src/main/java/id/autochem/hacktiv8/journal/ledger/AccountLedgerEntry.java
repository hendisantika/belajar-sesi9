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
 * Satu baris buku besar (general ledger) per akun, dengan saldo berjalan sesuai saldo normal akun.
 * Kontrak ini dikonsumsi report-service lewat HTTP Service Client (LedgerClient).
 */
public record AccountLedgerEntry(LocalDate entryDate, String entryNo, String description,
                                 BigDecimal debit, BigDecimal credit, BigDecimal balance) {
}
