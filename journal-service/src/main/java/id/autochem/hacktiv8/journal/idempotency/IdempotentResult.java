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
 * Hasil operasi idempotent.
 *
 * @param replayed {@code true} bila respons diambil dari penyimpanan (request duplikat), dikirim ke client
 *                 sebagai header {@code Idempotent-Replayed: true}
 */
public record IdempotentResult<T>(T body, boolean replayed) {
}
