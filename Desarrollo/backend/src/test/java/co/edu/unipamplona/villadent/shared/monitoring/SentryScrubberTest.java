package co.edu.unipamplona.villadent.shared.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import io.sentry.Breadcrumb;
import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.protocol.Request;
import io.sentry.protocol.SentryTransaction;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SentryScrubberTest {

    @Test
    @DisplayName("hides the token of the managed appointment API, keeping the action")
    void hidesTheManagedAppointmentToken() {
        assertThat(SentryScrubber.scrub("/api/v1/public/appointments/manage/AbC123/reschedule"))
                .isEqualTo("/api/v1/public/appointments/manage/[token]/reschedule");
    }

    @Test
    @DisplayName("hides token query parameters and keeps the others")
    void hidesTokenQueryParameters() {
        assertThat(SentryScrubber.scrub("hub.mode=subscribe&hub.verify_token=abc"))
                .isEqualTo("hub.mode=subscribe&hub.verify_token=[Filtered]");
        assertThat(SentryScrubber.scrub("https://x.me/restablecer-contrasena?token=s3cr3t&x=1"))
                .isEqualTo("https://x.me/restablecer-contrasena?token=[Filtered]&x=1");
    }

    @Test
    @DisplayName("leaves a URL without secrets untouched, and null as null")
    void leavesOtherUrlsUntouched() {
        assertThat(SentryScrubber.scrub("/api/v1/public/dentists")).isEqualTo("/api/v1/public/dentists");
        assertThat(SentryScrubber.scrub(null)).isNull();
    }

    @Test
    @DisplayName("scrubs the request, drops its body and cookies, and scrubs the transaction and breadcrumbs")
    void scrubsAnErrorEvent() {
        SentryEvent event = new SentryEvent();
        Request request = new Request();
        request.setUrl("https://api.x.me/api/v1/public/appointments/manage/tok1");
        request.setQueryString("token=tok2");
        request.setData(java.util.Map.of("patientPhone", "3001234567"));
        request.setCookies("session=abc");
        event.setRequest(request);
        event.setTransaction("GET /api/v1/public/appointments/manage/tok1");
        Breadcrumb breadcrumb = new Breadcrumb();
        breadcrumb.setData("url", "/api/v1/public/appointments/manage/tok3/cancel");
        event.addBreadcrumb(breadcrumb);

        SentryEvent scrubbed = new SentryScrubber().execute(event, new Hint());

        assertThat(scrubbed.getRequest().getUrl())
                .isEqualTo("https://api.x.me/api/v1/public/appointments/manage/[token]");
        assertThat(scrubbed.getRequest().getQueryString()).isEqualTo("token=[Filtered]");
        assertThat(scrubbed.getRequest().getData()).isNull();
        assertThat(scrubbed.getRequest().getCookies()).isNull();
        assertThat(scrubbed.getTransaction()).isEqualTo("GET /api/v1/public/appointments/manage/[token]");
        assertThat(scrubbed.getBreadcrumbs().get(0).getData("url"))
                .isEqualTo("/api/v1/public/appointments/manage/[token]/cancel");
    }

    @Test
    @DisplayName("scrubs the request of a performance transaction")
    void scrubsATransaction() {
        SentryTransaction transaction = new SentryTransaction(
                "GET /api/v1/public/appointments/manage/{token}", 0.0, 1.0, List.of(), Map.of(), null);
        Request request = new Request();
        request.setUrl("/api/v1/public/appointments/manage/tok1");
        transaction.setRequest(request);

        SentryTransaction scrubbed = new SentryScrubber().execute(transaction, new Hint());

        assertThat(scrubbed.getRequest().getUrl()).isEqualTo("/api/v1/public/appointments/manage/[token]");
    }
}
