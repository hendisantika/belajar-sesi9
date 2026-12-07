package id.autochem.hacktiv8.journal.journal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
 * DTO kontrak jurnal (lihat openapi.yml, schema {@code Journal} & {@code CreateJournalRequest}).
 */
public final class JournalDtos {

    private JournalDtos() {
    }

    public record CreateJournalRequest(
            @NotNull LocalDate entryDate,
            @NotBlank @Size(max = 255) String description,
            @NotNull @Size(min = 2, message = "minimal 2 baris") List<@Valid LineRequest> lines) {
    }

    public record LineRequest(
            @NotBlank String accountCode,
            @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal debit,
            @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal credit,
            @Size(max = 255) String memo) {
    }

    public record JournalResponse(Long id, String entryNo, LocalDate entryDate, String description,
                                  JournalStatus status, Instant postedAt,
                                  BigDecimal totalDebit, BigDecimal totalCredit, List<LineResponse> lines) {

        public static JournalResponse from(JournalEntry j) {
            return new JournalResponse(j.getId(), j.getEntryNo(), j.getEntryDate(), j.getDescription(),
                    j.getStatus(), j.getPostedAt(), j.totalDebit(), j.totalCredit(),
                    j.getLines().stream().map(LineResponse::from).toList());
        }
    }

    public record LineResponse(int lineNo, String accountCode, String accountName,
                               BigDecimal debit, BigDecimal credit, String memo) {

        static LineResponse from(JournalLine l) {
            return new LineResponse(l.getLineNo(), l.getAccount().getCode(), l.getAccount().getName(),
                    l.getDebit(), l.getCredit(), l.getMemo());
        }
    }

    /** Ringkasan untuk daftar jurnal (tanpa baris). */
    public record JournalSummary(Long id, String entryNo, LocalDate entryDate, String description,
                                 JournalStatus status) {

        public static JournalSummary from(JournalEntry j) {
            return new JournalSummary(j.getId(), j.getEntryNo(), j.getEntryDate(), j.getDescription(), j.getStatus());
        }
    }
}
