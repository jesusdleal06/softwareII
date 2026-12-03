package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.SaveClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The WhatsApp webhook of the platform (spec 5.6, CP-RF14-11). Meta signs with
 * the app secret of the platform, because one Meta app serves every clinic, and
 * the clinic of an event is the owner of {@code metadata.phone_number_id}.
 *
 * <p>This task only acknowledges events: a known clinic answers 200 and nothing
 * is stored, and an unknown number answers 200 without any effect either, so
 * Meta stops retrying instead of failing forever on a clinic that is gone.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "app.whatsapp.app-secret=" + WhatsAppWebhookIntegrationTest.APP_SECRET,
        "app.whatsapp.webhook-verify-token=" + WhatsAppWebhookIntegrationTest.VERIFY_TOKEN
})
@AutoConfigureMockMvc
public class WhatsAppWebhookIntegrationTest {

    static final String APP_SECRET = "plataforma-app-secret";
    static final String VERIFY_TOKEN = "token-de-verificacion";

    private static final String WEBHOOK = "/api/v1/public/whatsapp/webhook";
    private static final String SIGNATURE_HEADER = "X-Hub-Signature-256";

    /**
     * Every table that a webhook could touch: reminders, appointments, patients,
     * verification codes and credentials. A webhook must leave every count alone.
     */
    private static final List<String> TABLES = List.of(
            "clinicas",
            "configuracion_clinica",
            "credenciales_whatsapp",
            "citas",
            "recordatorios",
            "pacientes",
            "codigos_verificacion",
            "tokens_verificacion",
            "reportes_generados");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SaveClinicWhatsAppCredentialsUseCase saveCredentials;

    @Test
    @DisplayName("CP-RF14-11: un webhook firmado con un phone_number_id desconocido responde 200 y no guarda ni cambia nada")
    void unknownPhoneNumberIdIsAcknowledgedWithoutEffect() throws Exception {
        String body = payloadWithPhoneNumberId(uniquePhoneNumberId());
        Map<String, Long> before = tableCounts();

        mockMvc.perform(post(WEBHOOK)
                        .header(SIGNATURE_HEADER, signatureOf(APP_SECRET, body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(UTF_8)))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        assertThat(tableCounts()).isEqualTo(before);
    }

    @Test
    @DisplayName("Un webhook con una firma inválida se rechaza y no cambia nada")
    void anInvalidSignatureIsRejected() throws Exception {
        String body = payloadWithPhoneNumberId(uniquePhoneNumberId());
        Map<String, Long> before = tableCounts();

        mockMvc.perform(post(WEBHOOK)
                        .header(SIGNATURE_HEADER, signatureOf("otro-secreto", body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(UTF_8)))
                .andExpect(status().isUnauthorized());

        assertThat(tableCounts()).isEqualTo(before);
    }

    @Test
    @DisplayName("Un webhook firmado sobre otro cuerpo se rechaza")
    void aSignatureOfAnotherBodyIsRejected() throws Exception {
        String signedBody = payloadWithPhoneNumberId(uniquePhoneNumberId());
        String sentBody = payloadWithPhoneNumberId(uniquePhoneNumberId());

        mockMvc.perform(post(WEBHOOK)
                        .header(SIGNATURE_HEADER, signatureOf(APP_SECRET, signedBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sentBody.getBytes(UTF_8)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un webhook sin la cabecera de firma se rechaza")
    void aWebhookWithoutSignatureIsRejected() throws Exception {
        String body = payloadWithPhoneNumberId(uniquePhoneNumberId());
        Map<String, Long> before = tableCounts();

        mockMvc.perform(post(WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(UTF_8)))
                .andExpect(status().isUnauthorized());

        assertThat(tableCounts()).isEqualTo(before);
    }

    @Test
    @DisplayName("Un webhook firmado de una clínica conocida se reconoce con 200 y no guarda nada")
    void aKnownClinicIsAcknowledgedWithoutStoringAnything() throws Exception {
        long clinicId = TenantTestSupport.createClinic(
                jdbcTemplate, "webhook-" + UUID.randomUUID(), "Clínica del webhook", true);
        String phoneNumberId = uniquePhoneNumberId();
        saveCredentials.save(clinicId, new SaveClinicWhatsAppCredentialsUseCase
                .SaveClinicWhatsAppCredentialsCommand(
                        phoneNumberId, "573001112233", "token-clinica", "recordatorio", null, null, "es", null));
        String body = payloadWithPhoneNumberId(phoneNumberId);
        Map<String, Long> before = tableCounts();

        mockMvc.perform(post(WEBHOOK)
                        .header(SIGNATURE_HEADER, signatureOf(APP_SECRET, body))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(UTF_8)))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        assertThat(tableCounts()).isEqualTo(before);
    }

    @Test
    @DisplayName("El handshake de suscripción devuelve el challenge con el token configurado")
    void theSubscriptionHandshakeEchoesTheChallenge() throws Exception {
        mockMvc.perform(get(WEBHOOK)
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", VERIFY_TOKEN)
                        .param("hub.challenge", "884422"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("884422"));
    }

    @Test
    @DisplayName("El handshake se rechaza con un token distinto")
    void theSubscriptionHandshakeRejectsAnotherToken() throws Exception {
        mockMvc.perform(get(WEBHOOK)
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "otro-token")
                        .param("hub.challenge", "884422"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    @DisplayName("El handshake se rechaza cuando el modo no es subscribe")
    void theSubscriptionHandshakeRejectsAnotherMode() throws Exception {
        mockMvc.perform(get(WEBHOOK)
                        .param("hub.mode", "unsubscribe")
                        .param("hub.verify_token", VERIFY_TOKEN)
                        .param("hub.challenge", "884422"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    private Map<String, Long> tableCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String table : TABLES) {
            counts.put(table, jdbcTemplate.queryForObject("select count(*) from " + table, Long.class));
        }
        return counts;
    }

    private static String uniquePhoneNumberId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /** The body Meta sends for an event: the clinic lives in the metadata of the change. */
    private static String payloadWithPhoneNumberId(String phoneNumberId) {
        return """
                {"object":"whatsapp_business_account","entry":[{"id":"1234567890","changes":[{"field":"messages",\
                "value":{"messaging_product":"whatsapp",\
                "metadata":{"display_phone_number":"573001112233","phone_number_id":"%s"},\
                "messages":[]}}]}]}""".formatted(phoneNumberId);
    }

    /** The {@code X-Hub-Signature-256} header of Meta: {@code sha256=<hex>}. */
    public static String signatureOf(String secret, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256"));
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body.getBytes(UTF_8)));
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
