package id.autochem.hacktiv8.report.client;

import id.autochem.hacktiv8.report.common.BadRequestException;
import id.autochem.hacktiv8.report.common.BusinessConflictException;
import id.autochem.hacktiv8.report.common.NotFoundException;
import id.autochem.hacktiv8.report.common.ServiceUnavailableException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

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
 * Step 7: dipanggil saat panggilan gagal atau circuit OPEN; menerima penyebab kegagalan.
 * Error 4xx dari journal-service (sudah diterjemahkan {@link JournalErrorDecoder}) BUKAN gangguan layanan,
 * jadi diteruskan apa adanya. Selain itu -> {@link ServiceUnavailableException} (503), bukan data palsu.
 */
@Component
class JournalClientFallback implements FallbackFactory<JournalClient> {

    @Override
    public JournalClient create(Throwable cause) {                       // dipanggil saat gagal/circuit open
        return asOf -> {
            if (cause instanceof BadRequestException || cause instanceof NotFoundException
                    || cause instanceof BusinessConflictException) {
                throw (RuntimeException) cause;
            }
            throw new ServiceUnavailableException("journal-service tidak tersedia: " + cause.getMessage());
        };
    }
}
// Aktifkan: spring.cloud.openfeign.circuitbreaker.enabled=true
