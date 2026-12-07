package id.autochem.hacktiv8.report.report;

import id.autochem.hacktiv8.report.ledger.GeneralLedgerReport;
import id.autochem.hacktiv8.report.ledger.LedgerFacade;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
    private final LedgerFacade ledger;

    ReportController(TrialBalanceService service, LedgerFacade ledger) {
        this.service = service;
        this.ledger = ledger;
    }

    /** Neraca saldo per tanggal. Via gateway: GET /api/v1/reports/trial-balance?asOf=2026-11-30 */
    @GetMapping("/trial-balance")
    ReportTrialBalance trialBalance(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return service.asOf(asOf);
    }

    /** Buku besar per akun (via HTTP Service Client + @CircuitBreaker/@Retry). GET /api/v1/reports/ledger/1102?asOf=... */
    @GetMapping("/ledger/{accountCode}")
    GeneralLedgerReport ledger(@PathVariable String accountCode,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return GeneralLedgerReport.of(accountCode, asOf, ledger.ledger(accountCode, asOf));
    }
}
