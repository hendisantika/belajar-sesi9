package id.autochem.hacktiv8.report.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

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
 * Klien HTTP ke journal-service. URL memakai NAMA SERVICE (http://journal-service), bukan host:port;
 * alamat instance dicari lewat Eureka dan dipilih oleh Spring Cloud LoadBalancer.
 */
@Component
public class JournalClient {

    private final RestClient journal;

    public JournalClient(RestClient.Builder builder,
                         @Value("${report.journal-service.base-url:http://journal-service}") String baseUrl) {
        this.journal = builder.baseUrl(baseUrl).build();
    }

    public JournalTrialBalance trialBalance(LocalDate asOf) {
        return journal.get().uri("/api/v1/ledger/trial-balance?asOf={d}", asOf)
                .retrieve().body(JournalTrialBalance.class);
    }
}
