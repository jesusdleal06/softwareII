package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupConfig;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupException;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppEmbeddedSignupClient;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "app.whatsapp.app-id=test-app-id",
        "app.whatsapp.config-id=test-config-id",
        "app.whatsapp.graph-version=v23.0",
        "app.whatsapp.app-secret=" + WhatsAppEmbeddedSignupIntegrationTest.APP_SECRET,
        "app.whatsapp.webhook-verify-token=test-verify-token"
})
@AutoConfigureMockMvc
class WhatsAppEmbeddedSignupIntegrationTest {

    static final String APP_SECRET = "test-app-secret";
    private static final String PASSWORD = "clave-segura";
    private static final String CLINIC_INTENTS = "/api/v1/clinic/whatsapp/embedded-signup-intents";
    private static final String CLINIC_COMPLETIONS = "/api/v1/clinic/whatsapp/embedded-signup-completions";
    private static final String CLINIC_STATUS = "/api/v1/clinic/whatsapp/status";
    private static final String PLATFORM_CLINIC = "/api/v1/platform/clinics/{clinicId}/whatsapp";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate db;
    @Autowired
    @Qualifier("platformJdbcTemplate")
    private JdbcTemplate platformDb;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordHasher passwordHasher;
    @Autowired
    private FakeMetaClient meta;

    private long clinicA;
    private long clinicB;
    private String slugA;
    private String slugB;
    private String tokenA;
    private String tokenB;
    private String tokenB2;
    private String odontologoToken;
    private String platformToken;
    private long userA;

    @BeforeEach
    void setUp() throws Exception {
        meta.reset();
        slugA = "wa-a-" + UUID.randomUUID();
        slugB = "wa-b-" + UUID.randomUUID();
        clinicA = TenantTestSupport.createClinic(db, slugA, "WhatsApp A", true);
        clinicB = TenantTestSupport.createClinic(db, slugB, "WhatsApp B", true);
        String emailA = TenantTestSupport.uniqueEmail("aux-a");
        userA = TenantTestSupport.createUser(
                db, clinicA, "Auxiliar A", emailA, passwordHasher.hash(PASSWORD), "AUXILIAR");
        tokenA = TenantTestSupport.login(mockMvc, slugA, emailA, PASSWORD);
        String emailB = TenantTestSupport.uniqueEmail("aux-b");
        TenantTestSupport.createUser(
                db, clinicB, "Auxiliar B", emailB, passwordHasher.hash(PASSWORD), "AUXILIAR");
        tokenB = TenantTestSupport.login(mockMvc, slugB, emailB, PASSWORD);
        String emailB2 = TenantTestSupport.uniqueEmail("aux-b2");
        TenantTestSupport.createUser(
                db, clinicB, "Auxiliar B dos", emailB2, passwordHasher.hash(PASSWORD), "AUXILIAR");
        tokenB2 = TenantTestSupport.login(mockMvc, slugB, emailB2, PASSWORD);
        String emailOd = TenantTestSupport.uniqueEmail("od");
        TenantTestSupport.createUser(
                db, clinicA, "Odontólogo A", emailOd, passwordHasher.hash(PASSWORD), "ODONTOLOGO");
        odontologoToken = TenantTestSupport.login(mockMvc, slugA, emailOd, PASSWORD);
        platformToken = platformLogin();
    }

    @Test
    @DisplayName("CP-RF14-22: la auxiliar completa la conexión con el fake de Meta y el estado queda conectado_sin_plantillas")
    void auxiliaryCompletesTheFlow() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        assertThat(intent.appId()).isEqualTo("test-app-id");
        assertThat(intent.configId()).isEqualTo("test-config-id");
        assertThat(intent.graphVersion()).isEqualTo("v23.0");

        String waba = uniqueWaba();
        String phone = uniquePhone();
        String body = complete(tokenA, intent, waba, phone, "123456");
        assertThat(body).doesNotContain("token").doesNotContain("pin");
        mockMvc.perform(get(CLINIC_STATUS).header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.origin").value("embedded"))
                .andExpect(jsonPath("$.state").value("conectado_sin_plantillas"))
                .andExpect(jsonPath("$.wabaId").value(waba))
                .andExpect(jsonPath("$.phoneNumberId").value(phone));
    }

    @Test
    @DisplayName("CP-RF14-23: un odontólogo recibe 403 con el mensaje exacto al crear la intención")
    void dentistCannotStartTheFlow() throws Exception {
        mockMvc.perform(post(CLINIC_INTENTS).header(HttpHeaders.AUTHORIZATION, bearer(odontologoToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WHATSAPP_PERMISSION_DENIED"))
                .andExpect(jsonPath("$.detail")
                        .value("No tienes permiso para conectar el WhatsApp de esta clínica."));
    }

    @Test
    @DisplayName("CP-RF14-24: una intención expirada responde 410 con el mensaje exacto")
    void expiredIntentIsRejected() throws Exception {
        UUID intentId = UUID.randomUUID();
        String state = "state-" + UUID.randomUUID();
        platformDb.update("""
                insert into intenciones_embedded_signup
                    (id, state_hash, id_clinica, id_usuario, creado_en, expira_en, usado_en)
                values (?, ?, ?, ?, now() - interval '20 minutes', now() - interval '10 minutes', null)
                """, intentId, sha256(state), clinicA, userA);

        completeRaw(tokenA, intentId.toString(), state, uniqueWaba(), uniquePhone(), "123456")
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("EMBEDDED_SIGNUP_INTENT_EXPIRED"))
                .andExpect(jsonPath("$.detail")
                        .value("La conexión con Meta expiró. Intenta de nuevo."));
    }

    @Test
    @DisplayName("CP-RF14-25: un state alterado responde 400 con el mensaje exacto")
    void alteredStateIsRejected() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        completeRaw(tokenA, intent.id(), "otro-state", uniqueWaba(), uniquePhone(), "123456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMBEDDED_SIGNUP_INTENT_INVALID"))
                .andExpect(jsonPath("$.detail")
                        .value("No pudimos validar la conexión con Meta. Intenta de nuevo."));
    }

    @Test
    @DisplayName("CP-RF14-26: una intención ya usada responde 409 con el mensaje exacto")
    void usedIntentIsRejected() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        String waba = uniqueWaba();
        String phone = uniquePhone();
        complete(tokenA, intent, waba, phone, "123456");

        completeRaw(tokenA, intent.id(), intent.state(), waba, phone, "123456")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMBEDDED_SIGNUP_INTENT_USED"))
                .andExpect(jsonPath("$.detail")
                        .value("Esta conexión ya se completó. Actualiza la página para ver el estado."));
    }

    @Test
    @DisplayName("CP-RF14-26: a concurrent second completion of the same intent is rejected and changes nothing")
    void concurrentSecondCompletionIsRejected() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        // Simulate the race: another completion marks the intent used after this request
        // already loaded it but before it reaches completeIntent in the repository.
        meta.duringRegister(() -> platformDb.update(
                "update intenciones_embedded_signup set usado_en = now() where id = ?",
                UUID.fromString(intent.id())));

        completeRaw(tokenA, intent.id(), intent.state(), uniqueWaba(), uniquePhone(), "123456")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMBEDDED_SIGNUP_INTENT_USED"))
                .andExpect(jsonPath("$.detail")
                        .value("Esta conexión ya se completó. Actualiza la página para ver el estado."));

        Integer credentials = platformDb.queryForObject(
                "select count(*) from credenciales_whatsapp where id_clinica = ?",
                Integer.class, clinicA);
        assertThat(credentials).isZero();
    }

    @Test
    @DisplayName("S2 §D13: manual credentials replace an embedded connection and its metadata")
    void manualCredentialsReplaceEmbeddedConnectionMetadata() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        complete(tokenA, intent, uniqueWaba(), uniquePhone(), "123456");
        assertThat(platformDb.queryForObject(
                "select origen from credenciales_whatsapp where id_clinica = ?",
                String.class, clinicA)).isEqualTo("embedded");

        String manualPhone = uniquePhone();
        mockMvc.perform(put(PLATFORM_CLINIC, clinicA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumberId":"%s","businessNumber":"573001112233",
                                 "token":"EAAB-manual","reminderTemplate":"recordatorio_cita"}
                                """.formatted(manualPhone)))
                .andExpect(status().isOk());

        assertThat(platformDb.queryForMap(
                """
                select origen, waba_id, pin_cifrado, estado_conexion, phone_number_id,
                       desconectado_en, motivo_desconexion
                  from credenciales_whatsapp where id_clinica = ?
                """, clinicA))
                .containsEntry("origen", "manual")
                .containsEntry("estado_conexion", "conectado_sin_plantillas")
                .containsEntry("phone_number_id", manualPhone);
        assertThat(platformDb.queryForObject(
                "select waba_id from credenciales_whatsapp where id_clinica = ?",
                String.class, clinicA)).isNull();
        assertThat(platformDb.queryForObject(
                "select pin_cifrado from credenciales_whatsapp where id_clinica = ?",
                byte[].class, clinicA)).isNull();
        assertThat(platformDb.queryForObject(
                "select desconectado_en from credenciales_whatsapp where id_clinica = ?",
                java.sql.Timestamp.class, clinicA)).isNull();
        assertThat(platformDb.queryForObject(
                "select motivo_desconexion from credenciales_whatsapp where id_clinica = ?",
                String.class, clinicA)).isNull();
    }

    @Test
    @DisplayName("CP-RF14-30: PARTNER_APP_UNINSTALLED deja la conexión en desconectado")
    void partnerAppUninstalledDisconnects() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        String waba = uniqueWaba();
        complete(tokenA, intent, waba, uniquePhone(), "123456");

        String payload = accountUpdate(waba, "PARTNER_APP_UNINSTALLED");
        mockMvc.perform(post("/api/v1/public/whatsapp/webhook")
                        .header("X-Hub-Signature-256", signatureOf(APP_SECRET, payload))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload.getBytes(UTF_8)))
                .andExpect(status().isOk());

        mockMvc.perform(get(CLINIC_STATUS).header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(false))
                .andExpect(jsonPath("$.state").value("desconectado"));
        assertThat(platformDb.queryForObject(
                "select estado_conexion from credenciales_whatsapp where id_clinica = ?",
                String.class, clinicA)).isEqualTo("desconectado");
    }

    @Test
    @DisplayName("CP-RF14-31: un account_update de una WABA desconocida responde 200 sin cambios")
    void unknownWabaAccountUpdateIsANoOp() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        complete(tokenA, intent, uniqueWaba(), uniquePhone(), "123456");

        String payload = accountUpdate("waba-desconocida-" + UUID.randomUUID(), "PARTNER_APP_UNINSTALLED");
        mockMvc.perform(post("/api/v1/public/whatsapp/webhook")
                        .header("X-Hub-Signature-256", signatureOf(APP_SECRET, payload))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload.getBytes(UTF_8)))
                .andExpect(status().isOk());

        mockMvc.perform(get(CLINIC_STATUS).header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(jsonPath("$.state").value("conectado_sin_plantillas"));
    }

    @Test
    @DisplayName("CP-RF14-34: el PIN y el token no aparecen en la respuesta y se guardan cifrados")
    void pinAndTokenAreNeverExposed() throws Exception {
        Intent intent = startClinicIntent(tokenA);
        String pin = "123456";
        String body = complete(tokenA, intent, uniqueWaba(), uniquePhone(), pin);
        assertThat(body).doesNotContain("EAAB-test-token");
        assertThat(body).doesNotContain("\"pin\"").doesNotContain("\"token\"");

        byte[] storedPin = platformDb.queryForObject(
                "select pin_cifrado from credenciales_whatsapp where id_clinica = ?", byte[].class, clinicA);
        byte[] storedToken = platformDb.queryForObject(
                "select token_cifrado from credenciales_whatsapp where id_clinica = ?", byte[].class, clinicA);
        assertThat(new String(storedPin, UTF_8)).doesNotContain(pin);
        assertThat(new String(storedToken, UTF_8)).doesNotContain("EAAB-test-token");
    }

    @Test
    @DisplayName("CP-RF14-35: la plataforma completa por id y una auxiliar no puede completar la intención de otra clínica")
    void platformCompletesAndClinicsAreIsolated() throws Exception {
        // The platform creates and completes the flow for clinic A by id.
        String platformIntentBody = mockMvc.perform(post(PLATFORM_CLINIC + "/embedded-signup-intents", clinicA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(platformToken)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String platformIntentId = JsonPath.read(platformIntentBody, "$.intentId");
        String platformState = JsonPath.read(platformIntentBody, "$.state");
        String waba = uniqueWaba();
        String phone = uniquePhone();
        mockMvc.perform(post(PLATFORM_CLINIC + "/embedded-signup-completions", clinicA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completionBody(platformIntentId, platformState, waba, phone, "123456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.origin").value("embedded"));

        // Clinic A's auxiliary cannot complete an intent that belongs to clinic B.
        Intent intentB = startClinicIntent(tokenB);
        completeRaw(tokenA, intentB.id(), intentB.state(), uniqueWaba(), uniquePhone(), "123456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMBEDDED_SIGNUP_INTENT_INVALID"));
    }

    // ------------------------------------------------------------------

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }

    private Intent startClinicIntent(String token) throws Exception {
        String body = mockMvc.perform(post(CLINIC_INTENTS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.intentId").isNotEmpty())
                .andExpect(jsonPath("$.state").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.pin").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return new Intent(
                JsonPath.read(body, "$.intentId"),
                JsonPath.read(body, "$.state"),
                JsonPath.read(body, "$.appId"),
                JsonPath.read(body, "$.configId"),
                JsonPath.read(body, "$.graphVersion"));
    }

    private String complete(String token, Intent intent, String waba, String phone, String pin) throws Exception {
        String body = completeRaw(token, intent.id(), intent.state(), waba, phone, pin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.state").value("conectado_sin_plantillas"))
                .andReturn().getResponse().getContentAsString();
        return body;
    }

    private org.springframework.test.web.servlet.ResultActions completeRaw(
            String token, String intentId, String state, String waba, String phone, String pin) throws Exception {
        return mockMvc.perform(post(CLINIC_COMPLETIONS)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(completionBody(intentId, state, waba, phone, pin)));
    }

    private static String completionBody(String intentId, String state, String waba, String phone, String pin) {
        return """
                {"intentId":"%s","state":"%s","code":"code-123","wabaId":"%s",
                 "phoneNumberId":"%s","businessId":null,"pin":"%s"}"""
                .formatted(intentId, state, waba, phone, pin);
    }

    private static String accountUpdate(String wabaId, String event) {
        return """
                {"object":"whatsapp_business_account","entry":[{"id":"%s",
                 "changes":[{"field":"account_update","value":{"event":"%s"}}]}]}"""
                .formatted(wabaId, event);
    }

    private static String uniqueWaba() {
        return "waba-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static String uniquePhone() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static String bearer(String token) {
        return TenantTestSupport.bearer(token);
    }

    private static byte[] sha256(String value) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256").digest(value.getBytes(UTF_8));
    }

    static String signatureOf(String secret, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256"));
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body.getBytes(UTF_8)));
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private record Intent(String id, String state, String appId, String configId,
                          String graphVersion) {
    }

    static final class FakeMetaClient implements WhatsAppEmbeddedSignupClient {
        private boolean pinInvalid;
        private Runnable duringRegister;

        void reset() {
            pinInvalid = false;
            duringRegister = null;
        }

        void pinInvalid() {
            pinInvalid = true;
        }

        void duringRegister(Runnable hook) {
            duringRegister = hook;
        }

        @Override
        public String exchangeCode(String code, MetaSignupConfig config) {
            return "EAAB-test-token";
        }

        @Override
        public void subscribeApp(String accessToken, String wabaId, MetaSignupConfig config) {
        }

        @Override
        public void registerPhone(String accessToken, String phoneNumberId, String pin, MetaSignupConfig config) {
            if (duringRegister != null) {
                duringRegister.run();
            }
            if (pinInvalid) {
                throw new MetaSignupException("PIN inválido", true);
            }
        }
    }

    @TestConfiguration
    static class FakeMetaConfiguration {
        @Bean
        @Primary
        FakeMetaClient fakeMetaClient() {
            return new FakeMetaClient();
        }
    }
}
