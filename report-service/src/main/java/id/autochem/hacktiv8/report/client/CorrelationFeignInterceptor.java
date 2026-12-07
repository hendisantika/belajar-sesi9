package id.autochem.hacktiv8.report.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import id.autochem.hacktiv8.report.common.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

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
 * Teruskan X-Correlation-Id (dari MDC, diisi CorrelationIdFilter) ke service berikutnya lewat OpenFeign.
 */
@Component
class CorrelationFeignInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        String id = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (id != null) {
            template.header(CorrelationIdFilter.HEADER, id);
        }
    }
}
