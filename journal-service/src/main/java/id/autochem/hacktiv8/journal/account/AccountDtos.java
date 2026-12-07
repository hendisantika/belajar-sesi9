package id.autochem.hacktiv8.journal.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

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
 * DTO kontrak COA (lihat openapi.yml, schema {@code Account} & {@code CreateAccountRequest}).
 * Entity JPA tidak pernah dikirim langsung ke client.
 */
public final class AccountDtos {

    private AccountDtos() {
    }

    public record AccountResponse(String code, String name, AccountType type,
                                  NormalBalance normalBalance, boolean active) {

        public static AccountResponse from(Account a) {
            return new AccountResponse(a.getCode(), a.getName(), a.getType(), a.getNormalBalance(), a.isActive());
        }
    }

    public record CreateAccountRequest(
            @NotBlank @Pattern(regexp = "\\d{4,10}", message = "kode akun harus 4-10 digit") String code,
            @NotBlank @Size(max = 100) String name,
            @NotNull AccountType type) {
    }
}
