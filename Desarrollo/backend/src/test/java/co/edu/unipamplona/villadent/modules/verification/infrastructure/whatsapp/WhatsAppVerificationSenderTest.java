package co.edu.unipamplona.villadent.modules.verification.infrastructure.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.error.VerificationDeliveryException;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WhatsAppVerificationSenderTest {

    private static final String PHONE = "3143625362";
    private static final String CODE = "123456";
    private static final String TEMPLATE = "verificacion_villadent";
    private static final String PHONE_NUMBER_ID = "109900000000001";
    private static final long CLINIC_A = 1L;
    private static final long CLINIC_B = 2L;

    private HttpServer server;
    private final List<String> paths = new CopyOnWriteArrayList<>();
    private final List<String> authorizations = new CopyOnWriteArrayList<>();

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        if (server != null) {
            server.stop(0);
        }
    }

    private String startServer(AtomicReference<String> body) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            paths.add(exchange.getRequestURI().getPath());
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            authorizations.add(authorization == null ? "" : authorization);
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** The credentials row of a clinic, as the use case returns it on every send. */
    private static ClinicWhatsAppCredentials credentials(
            long clinicId, String token, String phoneNumberId, String template, String language) {
        return new ClinicWhatsAppCredentials(
                clinicId, phoneNumberId, "573001234567", token,
                "recordatorio", template, null, language, true);
    }

    /** The credentials of several clinics, looked up by the clinic of the send. */
    private static final class FakeCredentials implements GetClinicWhatsAppCredentialsUseCase {

        private final Map<Long, ClinicWhatsAppCredentials> byClinic = new HashMap<>();

        FakeCredentials(ClinicWhatsAppCredentials... rows) {
            for (ClinicWhatsAppCredentials row : rows) {
                byClinic.put(row.clinicId(), row);
            }
        }

        @Override
        public Optional<ClinicWhatsAppCredentials> forClinic(Long clinicId) {
            return Optional.ofNullable(byClinic.get(clinicId));
        }

        @Override
        public void invalidate(Long clinicId) {
            byClinic.remove(clinicId);
        }
    }

    @Test
    @DisplayName("CP-RF02-04: the authentication template carries the code in the body and the URL button")
    void theAuthenticationTemplateCarriesTheCode() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        String url = startServer(body);
        var sender = new WhatsAppVerificationSender(url, new FakeCredentials(
                credentials(CLINIC_A, "token", PHONE_NUMBER_ID, TEMPLATE, "es")));

        TenantContext.runWith(CLINIC_A, () -> sender.sendVerificationCode(PHONE, CODE));

        String payload = body.get();
        assertThat((String) JsonPath.read(payload, "$.messaging_product")).isEqualTo("whatsapp");
        assertThat((String) JsonPath.read(payload, "$.type")).isEqualTo("template");
        assertThat((String) JsonPath.read(payload, "$.template.name")).isEqualTo(TEMPLATE);
        assertThat((String) JsonPath.read(payload, "$.template.language.code")).isEqualTo("es");

        List<String> bodyTexts =
                JsonPath.read(payload, "$.template.components[?(@.type == 'body')].parameters[*].text");
        assertThat(bodyTexts).containsExactly(CODE);

        List<String> buttonTypes =
                JsonPath.read(payload, "$.template.components[?(@.type == 'button')].sub_type");
        assertThat(buttonTypes).containsExactly("url");
        List<String> buttonIndexes =
                JsonPath.read(payload, "$.template.components[?(@.type == 'button')].index");
        assertThat(buttonIndexes).containsExactly("0");
        List<String> buttonTexts =
                JsonPath.read(payload, "$.template.components[?(@.type == 'button')].parameters[*].text");
        assertThat(buttonTexts).containsExactly(CODE);
    }

    @Test
    @DisplayName("CP-RF02-04: the recipient carries the Colombian country code")
    void theRecipientUsesTheColombianCountryCode() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        String url = startServer(body);
        var sender = new WhatsAppVerificationSender(url, new FakeCredentials(
                credentials(CLINIC_A, "token", PHONE_NUMBER_ID, TEMPLATE, "es")));

        TenantContext.runWith(CLINIC_A, () -> sender.sendVerificationCode(PHONE, CODE));

        assertThat((String) JsonPath.read(body.get(), "$.to")).isEqualTo("573143625362");
    }

    @Test
    @DisplayName("CP-RF02-04: each clinic sends with its own number, token, template and language")
    void eachClinicSendsWithItsOwnCredentials() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        String url = startServer(body);
        String phoneNumberIdA = "109900000000001";
        String phoneNumberIdB = "109900000000002";
        var sender = new WhatsAppVerificationSender(url, new FakeCredentials(
                credentials(CLINIC_A, "token-a", phoneNumberIdA, "verificacion_a", "es"),
                credentials(CLINIC_B, "token-b", phoneNumberIdB, "verificacion_b", "es_MX")));

        TenantContext.runWith(CLINIC_A, () -> sender.sendVerificationCode(PHONE, CODE));
        TenantContext.runWith(CLINIC_B, () -> sender.sendVerificationCode(PHONE, CODE));

        assertThat(paths).containsExactly(
                "/" + phoneNumberIdA + "/messages",
                "/" + phoneNumberIdB + "/messages");
        assertThat(authorizations).containsExactly("Bearer token-a", "Bearer token-b");
    }

    @Test
    @DisplayName("CP-RF02-04: a clinic without credentials fails instead of using another clinic's")
    void aClinicWithoutCredentialsFails() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        String url = startServer(body);
        // Clinic B has credentials, clinic A does not: A must never borrow B's row.
        var sender = new WhatsAppVerificationSender(url, new FakeCredentials(
                credentials(CLINIC_B, "token-b", "109900000000002", "verificacion_b", "es")));

        assertThatThrownBy(() -> TenantContext.runWith(
                CLINIC_A, () -> sender.sendVerificationCode(PHONE, CODE)))
                .isInstanceOf(VerificationDeliveryException.class)
                .hasMessage(VerificationDeliveryException.MESSAGE);
        assertThat(paths).isEmpty();
    }

    @Test
    @DisplayName("CP-RF02-04: a clinic without a verification template reports the delivery failure")
    void aMissingVerificationTemplateFails() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        String url = startServer(body);
        var sender = new WhatsAppVerificationSender(url, new FakeCredentials(
                credentials(CLINIC_A, "token", PHONE_NUMBER_ID, " ", "es")));

        assertThatThrownBy(() -> TenantContext.runWith(
                CLINIC_A, () -> sender.sendVerificationCode(PHONE, CODE)))
                .isInstanceOf(VerificationDeliveryException.class)
                .hasMessage(VerificationDeliveryException.MESSAGE);
        assertThat(paths).isEmpty();
    }
}
