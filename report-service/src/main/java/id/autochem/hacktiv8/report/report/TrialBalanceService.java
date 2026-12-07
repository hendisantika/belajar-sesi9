package id.autochem.hacktiv8.report.report;

import id.autochem.hacktiv8.report.client.JournalClient;
import id.autochem.hacktiv8.report.common.ServiceUnavailableException;
import id.autochem.hacktiv8.report.report.ReportTrialBalance.Source;
import id.autochem.hacktiv8.report.snapshot.TrialBalanceSnapshotRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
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
 * Neraca saldo untuk laporan. Sumber kebenaran: journal-service. report-service menyimpan salinan
 * (read model) supaya laporan tetap bisa dibaca saat journal-service sedang tidak tersedia.
 * Sesi 9: pemanggilan lewat OpenFeign {@link JournalClient} (circuit breaker + fallbackFactory).
 */
@Service
public class TrialBalanceService {

    private static final Logger log = LoggerFactory.getLogger(TrialBalanceService.class);

    private final JournalClient journal;
    private final TrialBalanceSnapshotRepository snapshots;
    private final Clock clock;

    public TrialBalanceService(JournalClient journal, TrialBalanceSnapshotRepository snapshots, Clock clock) {
        this.journal = journal;
        this.snapshots = snapshots;
        this.clock = clock;
    }

    public ReportTrialBalance asOf(LocalDate date) {
        try {
            log.info("Ambil neraca saldo {} dari journal-service (OpenFeign)", date);
            var live = journal.trialBalance(date);
            snapshots.save(live, clock.instant());
            return ReportTrialBalance.of(live, Source.LIVE);
        } catch (ServiceUnavailableException e) {
            // dari JournalClientFallback: koneksi gagal, timeout, 5xx, tidak ada instance di Eureka, atau circuit OPEN.
            // Error 4xx (mis. 400 tanggal tidak valid) tidak ditangkap: diteruskan ke client apa adanya.
            log.warn("{}; memakai snapshot report_db untuk {}", e.getMessage(), date);
            return snapshots.find(date)
                    .map(s -> ReportTrialBalance.of(s, Source.SNAPSHOT))
                    .orElseThrow(() -> new ServiceUnavailableException(
                            "Neraca saldo " + date + " sementara tidak tersedia: journal-service tidak dapat dihubungi"
                                    + " dan belum ada snapshot"));
        }
    }
}
