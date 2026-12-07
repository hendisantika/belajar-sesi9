package id.autochem.hacktiv8.report.client;

import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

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
class JournalErrorDecoderTest {

    final JournalErrorDecoder decoder = new JournalErrorDecoder();

    static Response response(int status) {
        Request request = Request.create(Request.HttpMethod.GET, "http://journal-service/api/v1/ledger/trial-balance",
                Map.of(), null, StandardCharsets.UTF_8, null);
        return Response.builder().status(status).reason("x").request(request).headers(Map.of())
                .body("{}", StandardCharsets.UTF_8).build();
    }

    @ParameterizedTest
    @CsvSource({"400, BadRequestException", "404, NotFoundException", "409, BusinessConflictException",
            "422, BusinessConflictException"})
    void clientErrorsBecomeDomainExceptions(int status, String expected) {
        Exception e = decoder.decode("JournalClient#trialBalance(LocalDate)", response(status));

        assertThat(e.getClass().getSimpleName()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"500", "503"})
    void serverErrorsUseDefaultDecoder(int status) {
        assertThat(decoder.decode("JournalClient#trialBalance(LocalDate)", response(status)))
                .isInstanceOf(FeignException.class);
    }
}
