package id.autochem.hacktiv8.journal.journal;

import id.autochem.hacktiv8.journal.common.BusinessRuleException;
import id.autochem.hacktiv8.journal.config.PostingProperties;
import id.autochem.hacktiv8.journal.period.Period;
import id.autochem.hacktiv8.journal.period.PeriodRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
class PostingPolicyTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-03T03:00:00Z"), ZoneId.of("Asia/Jakarta"));

    PeriodRepository periods = mock(PeriodRepository.class);
    Period openPeriod = mock(Period.class);
    PostingProperties properties = new PostingProperties();
    PostingPolicy policy = new PostingPolicy(periods, properties, CLOCK);

    @BeforeEach
    void setUp() {
        when(openPeriod.isOpen()).thenReturn(true);
        when(periods.findContaining(any())).thenReturn(Optional.of(openPeriod));
    }

    @Test
    void acceptsDateWithinBackdateWindow() {
        assertThatCode(() -> policy.check(LocalDate.of(2026, 11, 26))).doesNotThrowAnyException();
    }

    @Test
    void rejectsDateBeyondBackdateWindow() {
        assertThatThrownBy(() -> policy.check(LocalDate.of(2026, 11, 25)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("batas backdate 7 hari");
    }

    @Test
    void refreshedPropertyIsUsedImmediately() {
        properties.setAllowBackdateDays(3);   // simulasi POST /actuator/refresh

        assertThatThrownBy(() -> policy.check(LocalDate.of(2026, 11, 29)))
                .hasMessageContaining("batas backdate 3 hari");
    }

    @Test
    void rejectsFutureDate() {
        assertThatThrownBy(() -> policy.check(LocalDate.of(2026, 12, 4)))
                .hasMessageContaining("masa depan");
    }

    @Test
    void rejectsClosedPeriod() {
        when(openPeriod.isOpen()).thenReturn(false);
        when(openPeriod.getCode()).thenReturn("2026-12");

        assertThatThrownBy(() -> policy.check(LocalDate.of(2026, 12, 1)))
                .hasMessageContaining("sudah ditutup");
    }
}
