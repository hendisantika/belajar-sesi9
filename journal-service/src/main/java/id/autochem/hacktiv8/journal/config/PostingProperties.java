package id.autochem.hacktiv8.journal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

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
 * Properti bisnis dari config-repo/journal-service.yml.
 * Class mutable (setter) agar di-rebind saat POST /actuator/refresh tanpa restart.
 */
@ConfigurationProperties(prefix = "accounting.posting")
public class PostingProperties {

    /** Berapa hari ke belakang tanggal jurnal masih boleh dibuat/diposting. */
    private int allowBackdateDays = 7;

    public int getAllowBackdateDays() {
        return allowBackdateDays;
    }

    public void setAllowBackdateDays(int allowBackdateDays) {
        this.allowBackdateDays = allowBackdateDays;
    }
}
