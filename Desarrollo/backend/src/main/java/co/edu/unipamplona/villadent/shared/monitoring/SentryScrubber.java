package co.edu.unipamplona.villadent.shared.monitoring;

import io.sentry.Breadcrumb;
import io.sentry.Hint;
import io.sentry.SentryBaseEvent;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import io.sentry.protocol.Request;
import io.sentry.protocol.SentryTransaction;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Keeps secrets out of what the API sends to Sentry. The personal appointment link and the
 * e-mail and webhook links carry a token that grants access, so the request URL, the query,
 * the transaction name and the breadcrumbs are rewritten, and the request body and cookies
 * are dropped, before an event leaves. Spring's
 * Sentry module registers this bean as its before-send callbacks.
 */
@Component
public class SentryScrubber implements SentryOptions.BeforeSendCallback,
        SentryOptions.BeforeSendTransactionCallback, SentryOptions.BeforeBreadcrumbCallback {

    private static final Pattern TOKEN_PATHS =
            Pattern.compile("(/cita/|/appointments/manage/)[^/?#\\s\"']+");
    private static final Pattern TOKEN_PARAMS =
            Pattern.compile("((?:^|[?&])(?:token|hub\\.verify_token)=)[^&#\\s\"']*");

    public static String scrub(String value) {
        if (value == null) {
            return null;
        }
        String paths = TOKEN_PATHS.matcher(value).replaceAll("$1[token]");
        return TOKEN_PARAMS.matcher(paths).replaceAll("$1[Filtered]");
    }

    @Override
    public SentryEvent execute(SentryEvent event, Hint hint) {
        scrubRequest(event);
        event.setTransaction(scrub(event.getTransaction()));
        if (event.getBreadcrumbs() != null) {
            event.getBreadcrumbs().forEach(this::scrubBreadcrumb);
        }
        return event;
    }

    @Override
    public SentryTransaction execute(SentryTransaction transaction, Hint hint) {
        scrubRequest(transaction);
        return transaction;
    }

    @Override
    public Breadcrumb execute(Breadcrumb breadcrumb, Hint hint) {
        scrubBreadcrumb(breadcrumb);
        return breadcrumb;
    }

    private static void scrubRequest(SentryBaseEvent event) {
        Request request = event.getRequest();
        if (request != null) {
            request.setUrl(scrub(request.getUrl()));
            request.setQueryString(scrub(request.getQueryString()));
            // Booking bodies carry the patient's name and phone; the session lives in cookies.
            request.setData(null);
            request.setCookies(null);
        }
    }

    private void scrubBreadcrumb(Breadcrumb breadcrumb) {
        breadcrumb.setMessage(scrub(breadcrumb.getMessage()));
        for (String key : breadcrumb.getData().keySet()) {
            if (breadcrumb.getData(key) instanceof String text) {
                breadcrumb.setData(key, scrub(text));
            }
        }
    }
}
