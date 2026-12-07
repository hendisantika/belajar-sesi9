package id.autochem.hacktiv8.auth.web;

import java.util.List;

/**
 * Created by IntelliJ IDEA.
 * Project : auth-service
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 08/12/26
 * Time: 04.10
 */
/**
 * DTO kontrak {@code GET /api/v1/auth/me} (lihat openapi.yml, schema {@code Me}).
 */
public record MeResponse(String username, List<String> roles) {
}
