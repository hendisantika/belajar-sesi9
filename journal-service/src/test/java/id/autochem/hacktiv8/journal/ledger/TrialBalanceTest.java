package id.autochem.hacktiv8.journal.ledger;

import id.autochem.hacktiv8.journal.account.AccountType;
import id.autochem.hacktiv8.journal.account.NormalBalance;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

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
class TrialBalanceTest {

    static AccountTotals totals(String code, AccountType type, String debit, String credit) {
        return new AccountTotals(code, code, type, type.normalBalance(), new BigDecimal(debit), new BigDecimal(credit));
    }

    @Test
    void netBalanceIsPlacedOnTheCorrectSide() {
        var tb = TrialBalance.of(LocalDate.of(2026, 11, 30), Instant.now(), List.of(
                totals("1102", AccountType.ASSET, "500.00", "25.00"),
                totals("3101", AccountType.EQUITY, "0.00", "500.00"),
                totals("6101", AccountType.EXPENSE, "25.00", "0.00")));

        assertThat(tb.lines()).extracting(TrialBalance.Line::accountCode, TrialBalance.Line::debit, TrialBalance.Line::credit)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("1102", new BigDecimal("475.00"), new BigDecimal("0.00")),
                        org.assertj.core.groups.Tuple.tuple("3101", new BigDecimal("0.00"), new BigDecimal("500.00")),
                        org.assertj.core.groups.Tuple.tuple("6101", new BigDecimal("25.00"), new BigDecimal("0.00")));
        assertThat(tb.totalDebit()).isEqualByComparingTo("500");
        assertThat(tb.totalCredit()).isEqualByComparingTo("500");
        assertThat(tb.balanced()).isTrue();
    }

    @Test
    void zeroBalanceAccountsAreOmitted() {
        var tb = TrialBalance.of(LocalDate.of(2026, 11, 30), Instant.now(), List.of(
                totals("1101", AccountType.ASSET, "100.00", "100.00")));

        assertThat(tb.lines()).isEmpty();
        assertThat(tb.balanced()).isTrue();
        assertThat(NormalBalance.DEBIT).isEqualTo(AccountType.ASSET.normalBalance());
    }
}
