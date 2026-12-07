package id.autochem.hacktiv8.journal.config;

import id.autochem.hacktiv8.journal.account.AccountService;
import id.autochem.hacktiv8.journal.journal.JournalService;
import id.autochem.hacktiv8.journal.ledger.LedgerService;
import id.autochem.hacktiv8.journal.ledger.TrialBalance;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
 * Profile lab: HTTP Basic aktif dengan user demo/demo123.
 */
@WebMvcTest
@Import(LabSecurityConfig.class)
@ActiveProfiles({"test", "lab"})
class LabSecurityConfigTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LedgerService ledger;

    @MockitoBean
    AccountService accounts;

    @MockitoBean
    JournalService journals;

    @Test
    void requestWithoutCredentialsIsRejected() throws Exception {
        mvc.perform(get("/api/v1/ledger/trial-balance").param("asOf", "2026-11-30"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void labUserCanAccess() throws Exception {
        when(ledger.trialBalance(any())).thenReturn(
                TrialBalance.of(LocalDate.of(2026, 11, 30), Instant.now(), List.of()));

        mvc.perform(get("/api/v1/ledger/trial-balance").param("asOf", "2026-11-30")
                        .with(httpBasic("demo", "demo123")))
                .andExpect(status().isOk());
    }
}
