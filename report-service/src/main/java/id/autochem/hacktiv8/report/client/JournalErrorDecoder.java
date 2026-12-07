package id.autochem.hacktiv8.report.client;

import feign.Response;
import feign.codec.ErrorDecoder;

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
 * Step 9: status error dari journal-service diterjemahkan menjadi exception domain report-service,
 * lalu dipetakan GlobalExceptionHandler ke error contract yang sama (ProblemDetail).
 * Didaftarkan khusus untuk journal-service di application.yml (bukan @Component agar tidak global).
 */
public class JournalErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultDecoder = new ErrorDecoder.Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        return JournalErrors.toDomainException(response.status())
                .map(Exception.class::cast)
                .orElseGet(() -> defaultDecoder.decode(methodKey, response));   // 5xx, dll.
    }
}
// Error dari service lain diterjemahkan menjadi exception domain report-service,
// lalu dipetakan GlobalExceptionHandler ke error contract yang sama (Sesi 3)
