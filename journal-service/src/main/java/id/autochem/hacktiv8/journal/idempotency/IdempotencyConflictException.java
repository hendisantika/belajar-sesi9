package id.autochem.hacktiv8.journal.idempotency;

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
 * Idempotency-Key yang sama dipakai untuk request yang berbeda (path atau body lain) -> HTTP 409.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String message) {
        super(message);
    }
}
