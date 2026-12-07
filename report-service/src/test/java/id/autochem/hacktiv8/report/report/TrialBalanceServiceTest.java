package id.autochem.hacktiv8.report.report;

import id.autochem.hacktiv8.report.client.JournalClient;
import id.autochem.hacktiv8.report.client.JournalTrialBalance;
import id.autochem.hacktiv8.report.common.NotFoundException;
import id.autochem.hacktiv8.report.common.ServiceUnavailableException;
import id.autochem.hacktiv8.report.snapshot.TrialBalanceSnapshotRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
class TrialBalanceServiceTest {

    static final LocalDate AS_OF = LocalDate.of(2026, 11, 30);
    static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");

    JournalClient journal = mock(JournalClient.class);
    TrialBalanceSnapshotRepository snapshots = mock(TrialBalanceSnapshotRepository.class);
    TrialBalanceService service = new TrialBalanceService(journal, snapshots, Clock.fixed(NOW, ZoneOffset.UTC));

    static JournalTrialBalance sample(Instant generatedAt) {
        return new JournalTrialBalance(AS_OF, generatedAt,
                List.of(new JournalTrialBalance.Line("1102", "Bank", "ASSET", new BigDecimal("100.00"), BigDecimal.ZERO)),
                new BigDecimal("100.00"), new BigDecimal("100.00"), true);
    }

    @Test
    void liveDataIsReturnedAndCopiedToReadModel() {
        var live = sample(NOW);
        when(journal.trialBalance(AS_OF)).thenReturn(live);

        var report = service.asOf(AS_OF);

        assertThat(report.source()).isEqualTo(ReportTrialBalance.Source.LIVE);
        assertThat(report.lastUpdatedAt()).isEqualTo(NOW);
        verify(snapshots).save(live, NOW);
    }

    @Test
    void fallsBackToSnapshotWhenJournalServiceIsDown() {
        Instant yesterday = NOW.minusSeconds(86_400);
        when(journal.trialBalance(AS_OF)).thenThrow(new ServiceUnavailableException("journal-service tidak tersedia: Connection refused"));
        when(snapshots.find(AS_OF)).thenReturn(Optional.of(sample(yesterday)));

        var report = service.asOf(AS_OF);

        assertThat(report.source()).isEqualTo(ReportTrialBalance.Source.SNAPSHOT);
        assertThat(report.lastUpdatedAt()).isEqualTo(yesterday);   // user melihat data ini sudah lama
    }

    @Test
    void failsWhenJournalServiceIsDownAndNoSnapshot() {
        when(journal.trialBalance(AS_OF)).thenThrow(new ServiceUnavailableException("journal-service tidak tersedia: no instances"));
        when(snapshots.find(AS_OF)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.asOf(AS_OF)).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void clientErrorFromJournalServiceIsNotMaskedBySnapshot() {
        when(journal.trialBalance(AS_OF)).thenThrow(new NotFoundException("Data tidak ditemukan di journal-service"));

        assertThatThrownBy(() -> service.asOf(AS_OF)).isInstanceOf(NotFoundException.class);
        verify(snapshots, never()).find(AS_OF);
    }
}
