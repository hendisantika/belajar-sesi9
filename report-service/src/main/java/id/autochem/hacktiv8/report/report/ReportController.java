package id.autochem.hacktiv8.report.report;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
@RestController
@RequestMapping("/api/v1/reports")
class ReportController {

    private final TrialBalanceService service;

    ReportController(TrialBalanceService service) {
        this.service = service;
    }

    /** Neraca saldo per tanggal. Via gateway: GET /api/v1/reports/trial-balance?asOf=2026-11-30 */
    @GetMapping("/trial-balance")
    ReportTrialBalance trialBalance(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return service.asOf(asOf);
    }

    @ExceptionHandler(JournalUnavailableException.class)
    ProblemDetail journalUnavailable(JournalUnavailableException e) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
        pd.setTitle("Journal Service Unavailable");
        return pd;
    }
}
