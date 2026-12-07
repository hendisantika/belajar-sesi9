package id.autochem.hacktiv8.report.common;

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
 * Request ke service lain ditolak karena tidak valid (400 dari downstream) -> HTTP 400.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
