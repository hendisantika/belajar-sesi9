package id.autochem.hacktiv8.journal.ledger;

import id.autochem.hacktiv8.journal.account.AccountType;
import id.autochem.hacktiv8.journal.account.NormalBalance;

import java.math.BigDecimal;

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
 * Proyeksi hasil query agregasi ledger per akun.
 */
public record AccountTotals(String accountCode, String accountName, AccountType accountType,
                            NormalBalance normalBalance, BigDecimal totalDebit, BigDecimal totalCredit) {
}
