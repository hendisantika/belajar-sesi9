package id.autochem.hacktiv8.auth.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    @GetMapping("/me")                              // siapa saya & apa peran saya
    MeResponse me(Authentication auth) {
        return new MeResponse(
                auth.getName(),
                auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        // Spring Security 7 juga menambahkan authority faktor (mis. FACTOR_PASSWORD)
                        .filter(a -> a.startsWith("ROLE_"))
                        .sorted()
                        .toList());
    }
}
// curl -u budi:secret http://localhost:8080/api/v1/auth/me
//   {"username":"budi","roles":["ROLE_ACCOUNTANT"]}
