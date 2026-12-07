package id.autochem.hacktiv8.journal.ledger;

import id.autochem.hacktiv8.journal.account.AccountType;

import java.math.BigDecimal;
import java.time.Instant;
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
/**
 * DTO kontrak neraca saldo (lihat openapi.yml, schema {@code TrialBalance}).
 * Kontrak ini juga dikonsumsi report-service, jadi perubahan breaking harus lewat /v2.
 */
public record TrialBalance(LocalDate asOf, Instant generatedAt, List<Line> lines,
                           BigDecimal totalDebit, BigDecimal totalCredit, boolean balanced) {

    public record Line(String accountCode, String accountName, AccountType accountType,
                       BigDecimal debit, BigDecimal credit) {
    }

    public static TrialBalance of(LocalDate asOf, Instant generatedAt, List<AccountTotals> totals) {
        List<Line> lines = totals.stream()
                .map(TrialBalance::toLine)
                .filter(l -> l.debit().signum() != 0 || l.credit().signum() != 0)
                .toList();
        BigDecimal debit = lines.stream().map(Line::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = lines.stream().map(Line::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new TrialBalance(asOf, generatedAt, lines, debit, credit, debit.compareTo(credit) == 0);
    }

    /** Saldo bersih ditempatkan di sisi debit atau kredit sesuai tandanya. */
    private static Line toLine(AccountTotals t) {
        BigDecimal net = t.totalDebit().subtract(t.totalCredit());
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        return net.signum() >= 0
                ? new Line(t.accountCode(), t.accountName(), t.accountType(), net, zero)
                : new Line(t.accountCode(), t.accountName(), t.accountType(), zero, net.negate());
    }
}
