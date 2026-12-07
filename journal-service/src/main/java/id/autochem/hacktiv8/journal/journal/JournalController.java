package id.autochem.hacktiv8.journal.journal;

import id.autochem.hacktiv8.journal.common.PageResponse;
import id.autochem.hacktiv8.journal.idempotency.IdempotentResult;
import id.autochem.hacktiv8.journal.journal.JournalDtos.CreateJournalRequest;
import id.autochem.hacktiv8.journal.journal.JournalDtos.JournalResponse;
import id.autochem.hacktiv8.journal.journal.JournalDtos.JournalSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
@RestController
@Validated
@RequestMapping("/api/v1/journals")
class JournalController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    static final String REPLAYED = "Idempotent-Replayed";
    static final String KEY_PATTERN = "[A-Za-z0-9._:-]{1,100}";

    private final JournalService service;

    JournalController(JournalService service) {
        this.service = service;
    }

    @GetMapping
    PageResponse<JournalSummary> list(@RequestParam(defaultValue = "0") @Min(0) int page,
                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(page, size);
    }

    @GetMapping("/{id}")
    JournalResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    /** Header Idempotency-Key opsional; bila dikirim, request duplikat tidak membuat jurnal kedua. */
    @PostMapping
    ResponseEntity<JournalResponse> create(
            @RequestHeader(name = IDEMPOTENCY_KEY, required = false) @Pattern(regexp = KEY_PATTERN) String key,
            @Valid @RequestBody CreateJournalRequest request) {
        return respond(HttpStatus.CREATED, service.create(request, key));
    }

    /**
     * Posting jurnal. Dengan Idempotency-Key, request kedua mendapat respons yang sama (200 + header
     * Idempotent-Replayed: true) dan ledger tetap satu mutasi. Tanpa key, posting ulang ditolak 422.
     */
    @PostMapping("/{id}/post")
    ResponseEntity<JournalResponse> post(
            @PathVariable Long id,
            @RequestHeader(name = IDEMPOTENCY_KEY, required = false) @Pattern(regexp = KEY_PATTERN) String key) {
        return respond(HttpStatus.OK, service.post(id, key));
    }

    private static ResponseEntity<JournalResponse> respond(HttpStatus status, IdempotentResult<JournalResponse> result) {
        return ResponseEntity.status(status)
                .header(REPLAYED, String.valueOf(result.replayed()))
                .body(result.body());
    }
}
