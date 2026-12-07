package id.autochem.hacktiv8.journal.idempotency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.HexFormat;
import java.util.function.Supplier;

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
 * Idempotency-Key untuk operasi POST (pembuatan & posting jurnal).
 * <ol>
 *   <li>Klaim key: {@code INSERT ... ON CONFLICT DO NOTHING}. Request paralel dengan key yang sama akan
 *       MENUNGGU sampai transaksi pertama commit/rollback (row lock unique index PostgreSQL).</li>
 *   <li>Key baru: jalankan aksi lalu simpan respons, semuanya di transaksi milik pemanggil.</li>
 *   <li>Key lama: kembalikan respons tersimpan tanpa menjalankan aksi lagi (tidak ada posting ganda).
 *       Bila key sama dipakai untuk request berbeda -> {@link IdempotencyConflictException} (409).</li>
 * </ol>
 * Bila aksi gagal (mis. 422), transaksi rollback termasuk klaim key, sehingga client boleh mencoba lagi.
 */
@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    public IdempotencyService(JdbcClient jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    /**
     * @param key     nilai header Idempotency-Key; {@code null} = tanpa idempotency (aksi langsung dijalankan)
     * @param scope   method + path, mis. {@code POST /api/v1/journals/77/post}
     * @param request body request (boleh {@code null}); ikut di-hash untuk mendeteksi key yang dipakai ulang
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public <T> IdempotentResult<T> execute(String key, String scope, Object request, int status,
                                           Class<T> responseType, Supplier<T> action) {
        if (key == null) {
            return new IdempotentResult<>(action.get(), false);
        }
        String hash = sha256(scope + "\n" + (request == null ? "" : json.writeValueAsString(request)));
        int claimed = jdbc.sql("""
                        INSERT INTO idempotency_key (idempotency_key, request_scope, request_hash, created_at)
                        VALUES (:key, :scope, :hash, :now)
                        ON CONFLICT (idempotency_key) DO NOTHING
                        """)
                .param("key", key).param("scope", scope).param("hash", hash)
                .param("now", Timestamp.from(clock.instant()))
                .update();

        if (claimed == 0) {
            var stored = jdbc.sql("SELECT request_hash, response_body::text FROM idempotency_key WHERE idempotency_key = :key")
                    .param("key", key)
                    .query((rs, n) -> new Stored(rs.getString(1), rs.getString(2)))
                    .single();
            if (!stored.hash().equals(hash)) {
                throw new IdempotencyConflictException(
                        "Idempotency-Key " + key + " sudah dipakai untuk request lain");
            }
            log.info("Idempotency-Key {} sudah diproses ({}), mengembalikan respons tersimpan", key, scope);
            return new IdempotentResult<>(json.readValue(stored.body(), responseType), true);
        }

        T result = action.get();
        jdbc.sql("""
                        UPDATE idempotency_key
                        SET response_status = :status, response_body = CAST(:body AS jsonb), completed_at = :now
                        WHERE idempotency_key = :key
                        """)
                .param("status", status)
                .param("body", json.writeValueAsString(result))
                .param("now", Timestamp.from(clock.instant()))
                .param("key", key)
                .update();
        return new IdempotentResult<>(result, false);
    }

    private record Stored(String hash, String body) {
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
