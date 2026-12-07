package id.autochem.hacktiv8.journal.account;

import id.autochem.hacktiv8.journal.account.AccountDtos.AccountResponse;
import id.autochem.hacktiv8.journal.account.AccountDtos.CreateAccountRequest;
import id.autochem.hacktiv8.journal.common.BusinessRuleException;
import id.autochem.hacktiv8.journal.common.NotFoundException;
import id.autochem.hacktiv8.journal.common.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
@Service
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public PageResponse<AccountResponse> list(int page, int size) {
        var result = accounts.findAll(PageRequest.of(page, size, Sort.by("code")));
        return PageResponse.of(result.map(AccountResponse::from));
    }

    public AccountResponse get(String code) {
        return AccountResponse.from(findByCode(code));
    }

    public Account findByCode(String code) {
        return accounts.findByCode(code)
                .orElseThrow(() -> new NotFoundException("Akun " + code + " tidak ditemukan"));
    }

    @Transactional
    public AccountResponse create(CreateAccountRequest request) {
        if (accounts.existsByCode(request.code())) {
            throw new BusinessRuleException("Kode akun " + request.code() + " sudah dipakai");
        }
        return AccountResponse.from(accounts.save(new Account(request.code(), request.name(), request.type())));
    }
}
