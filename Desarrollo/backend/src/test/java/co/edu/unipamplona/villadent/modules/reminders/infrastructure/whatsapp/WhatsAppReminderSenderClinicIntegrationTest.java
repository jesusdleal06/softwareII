package co.edu.unipamplona.villadent.modules.reminders.infrastructure.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.SaveClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * The reminder of a clinic leaves through that clinic's own WhatsApp number,
 * template and language. The sender asks for the credentials on every call, so a
 * configuration change is used by the next send and one clinic's credentials never
 * reach another clinic's message.
 *
 * <p>The WhatsApp Cloud API is a local recording server: the sender under test is
 * the real one, wired by {@code ReminderConfig} with the base URL of this server.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
class WhatsAppReminderSenderClinicIntegrationTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final WhatsAppStub WHATSAPP = WhatsAppStub.start();

    @DynamicPropertySource
    static void whatsAppApiUrl(DynamicPropertyRegistry registry) {
        registry.add("app.whatsapp.api-url", WHATSAPP::url);
    }

    @AfterAll
    static void stopWhatsApp() {
        WHATSAPP.stop();
    }

    @Autowired
    private SendDueRemindersUseCase sendDueReminders;

    @Autowired
    private ReminderRepository reminders;

    @Autowired
    private SaveClinicWhatsAppCredentialsUseCase saveCredentials;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearRequests() {
        WHATSAPP.clear();
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("CP-RF14-10: a due reminder of clinic B leaves with the phone number and template of clinic B")
    void clinicBUsesItsPhoneNumberAndTemplate() {
        long clinicB = newClinic("Clínica B");
        String phoneNumberId = uniquePhoneNumberId();
        saveCredentials(clinicB, phoneNumberId, "token-b", "recordatorio_b", "es_MX");
        long reminderId = seedDueReminder(clinicB);

        int sent = TenantContext.callWith(clinicB, sendDueReminders::sendDue);

        assertThat(sent).isEqualTo(1);
        WhatsAppRequest request = WHATSAPP.only();
        assertThat(request.path()).isEqualTo("/" + phoneNumberId + "/messages");
        assertThat(request.authorization()).isEqualTo("Bearer token-b");
        assertThat(templateName(request)).isEqualTo("recordatorio_b");
        assertThat(templateLanguage(request)).isEqualTo("es_MX");
        assertThat(status(clinicB, reminderId)).isEqualTo(ReminderStatus.ENVIADO);
    }

    @Test
    @DisplayName("CP-RF14-10: two clinics with due reminders never send with the credentials of the other")
    void eachClinicSendsWithItsOwnCredentials() {
        long clinicA = newClinic("Clínica A");
        long clinicB = newClinic("Clínica B");
        String phoneNumberIdA = uniquePhoneNumberId();
        String phoneNumberIdB = uniquePhoneNumberId();
        saveCredentials(clinicA, phoneNumberIdA, "token-a", "recordatorio_a", "es");
        saveCredentials(clinicB, phoneNumberIdB, "token-b", "recordatorio_b", "es_MX");
        long reminderA = seedDueReminder(clinicA);
        long reminderB = seedDueReminder(clinicB);

        TenantContext.runWith(clinicA, sendDueReminders::sendDue);
        TenantContext.runWith(clinicB, sendDueReminders::sendDue);

        assertThat(WHATSAPP.requests())
                .extracting(WhatsAppRequest::path)
                .containsExactly("/" + phoneNumberIdA + "/messages", "/" + phoneNumberIdB + "/messages");
        assertThat(WHATSAPP.requests())
                .extracting(WhatsAppRequest::authorization)
                .containsExactly("Bearer token-a", "Bearer token-b");
        assertThat(WHATSAPP.requests())
                .extracting(WhatsAppReminderSenderClinicIntegrationTest::templateName)
                .containsExactly("recordatorio_a", "recordatorio_b");
        assertThat(status(clinicA, reminderA)).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(status(clinicB, reminderB)).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(of(clinicA, reminderA).whatsAppMessageId()).isEqualTo("wamid.test.1");
        assertThat(of(clinicB, reminderB).whatsAppMessageId()).isEqualTo("wamid.test.1");
    }

    @Test
    @DisplayName("CP-RF14-10: a saved credentials change is used by the next send without a restart")
    void aRotatedTokenAndTemplateAreUsedOnTheNextSend() {
        long clinicB = newClinic("Clínica B");
        String phoneNumberId = uniquePhoneNumberId();
        saveCredentials(clinicB, phoneNumberId, "token-old", "recordatorio_old", "es");
        long firstReminder = seedDueReminder(clinicB);
        TenantContext.runWith(clinicB, sendDueReminders::sendDue);

        saveCredentials(clinicB, phoneNumberId, "token-new", "recordatorio_new", "es_MX");
        long secondReminder = seedDueReminder(clinicB);
        TenantContext.runWith(clinicB, sendDueReminders::sendDue);

        assertThat(WHATSAPP.requests())
                .extracting(WhatsAppRequest::authorization)
                .containsExactly("Bearer token-old", "Bearer token-new");
        assertThat(WHATSAPP.requests())
                .extracting(WhatsAppReminderSenderClinicIntegrationTest::templateName)
                .containsExactly("recordatorio_old", "recordatorio_new");
        assertThat(WHATSAPP.requests())
                .extracting(WhatsAppReminderSenderClinicIntegrationTest::templateLanguage)
                .containsExactly("es", "es_MX");
        assertThat(status(clinicB, firstReminder)).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(status(clinicB, secondReminder)).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(of(clinicB, firstReminder).whatsAppMessageId()).isEqualTo("wamid.test.1");
        assertThat(of(clinicB, secondReminder).whatsAppMessageId()).isEqualTo("wamid.test.2");
    }

    @Test
    @DisplayName("CP-RF14-10: a clinic without WhatsApp credentials fails instead of sending with another clinic's")
    void aClinicWithoutCredentialsFails() {
        long clinicB = newClinic("Clínica B sin WhatsApp");
        long reminderId = seedDueReminder(clinicB);

        TenantContext.runWith(clinicB, sendDueReminders::sendDue);

        assertThat(WHATSAPP.requests()).isEmpty();
        Reminder failed = of(clinicB, reminderId);
        assertThat(failed.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(failed.lastError()).contains("WhatsApp no está configurado.");
    }

    @Test
    @DisplayName("CP-RF14-36: an expired Meta token moves the clinic to requiere_reconexion")
    void anExpiredMetaTokenMovesTheClinicToReconnectionRequired() {
        long clinicB = newClinic("Clínica con token vencido");
        String phoneNumberId = uniquePhoneNumberId();
        saveCredentials(clinicB, phoneNumberId, "token-vencido", "recordatorio_b", "es");
        long reminderId = seedDueReminder(clinicB);
        WHATSAPP.failWithExpiredToken();

        TenantContext.runWith(clinicB, sendDueReminders::sendDue);

        assertThat(status(clinicB, reminderId)).isNotEqualTo(ReminderStatus.ENVIADO);
        assertThat(jdbcTemplate.queryForObject(
                "select estado_conexion from credenciales_whatsapp where id_clinica = ?",
                String.class, clinicB)).isEqualTo("requiere_reconexion");
    }

    private long newClinic(String name) {
        return TenantTestSupport.createClinic(
                jdbcTemplate, "recordatorio-" + UUID.randomUUID(), name, true);
    }

    private void saveCredentials(
            long clinicId, String phoneNumberId, String token, String template, String language) {
        saveCredentials.save(clinicId, new SaveClinicWhatsAppCredentialsUseCase
                .SaveClinicWhatsAppCredentialsCommand(
                        phoneNumberId, "573001112233", token, template, null, null, language, null));
    }

    private static String uniquePhoneNumberId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private long seedDueReminder(long clinicId) {
        long dentistId = TenantTestSupport.createDentist(
                jdbcTemplate, clinicId, "Dra. Recordatorio " + UUID.randomUUID());
        long procedureId = TenantTestSupport.createProcedure(
                jdbcTemplate, clinicId, "Limpieza " + UUID.randomUUID(), 30);
        TenantTestSupport.linkProcedure(jdbcTemplate, clinicId, procedureId, dentistId);
        long patientId = TenantTestSupport.createPatient(
                jdbcTemplate, clinicId, "Paciente Recordatorio", TenantTestSupport.uniquePhone());
        LocalDate day = LocalDate.now(BOGOTA).plusDays(3);
        long appointmentId = TenantTestSupport.createAppointment(
                jdbcTemplate, clinicId, patientId, dentistId, procedureId,
                day, LocalTime.of(10, 0), "REC-" + UUID.randomUUID().toString().substring(0, 8), "PENDIENTE");
        LocalDateTime due = LocalDateTime.now(BOGOTA).minusMinutes(5);
        return TenantContext.callWith(clinicId, () -> reminders.save(
                Reminder.scheduled(appointmentId, ReminderKind.RECORDATORIO, due)).id());
    }

    private Reminder of(long clinicId, long reminderId) {
        return TenantContext.callWith(clinicId, () -> reminders.findById(reminderId).orElseThrow());
    }

    private ReminderStatus status(long clinicId, long reminderId) {
        return of(clinicId, reminderId).status();
    }

    private static String templateName(WhatsAppRequest request) {
        return JsonPath.read(request.body(), "$.template.name");
    }

    private static String templateLanguage(WhatsAppRequest request) {
        return JsonPath.read(request.body(), "$.template.language.code");
    }

    private record WhatsAppRequest(
            String method, String path, String authorization, String body) {
    }

    /**
     * Stands in for the WhatsApp Cloud API: answers 200 to anything and keeps every
     * request, so the test can assert which number, token and template left.
     */
    private static final class WhatsAppStub {

        private final HttpServer server;
        private final List<WhatsAppRequest> requests = new CopyOnWriteArrayList<>();
        private volatile boolean failExpired;

        private WhatsAppStub(HttpServer server) {
            this.server = server;
        }

        static WhatsAppStub start() {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                WhatsAppStub stub = new WhatsAppStub(server);
                server.createContext("/", stub::handle);
                server.start();
                return stub;
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void stop() {
            server.stop(0);
        }

        void clear() {
            requests.clear();
            failExpired = false;
        }

        void failWithExpiredToken() {
            failExpired = true;
        }

        List<WhatsAppRequest> requests() {
            return List.copyOf(requests);
        }

        WhatsAppRequest only() {
            assertThat(requests).hasSize(1);
            return requests.get(0);
        }

        private void handle(HttpExchange exchange) throws IOException {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String path = exchange.getRequestURI().getPath();
            requests.add(new WhatsAppRequest(
                    exchange.getRequestMethod(),
                    path,
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    body));
            byte[] response;
            int status;
            if (failExpired) {
                status = 401;
                response = """
                        {"error":{"message":"Invalid OAuth access token","type":"OAuthException",
                         "code":190,"fbtrace_id":"test"}}"""
                        .getBytes(StandardCharsets.UTF_8);
            } else {
                status = 200;
                long requestNumber = requests.stream().filter(request -> request.path().equals(path)).count();
                response = "{\"messages\":[{\"id\":\"wamid.test.%d\"}]}"
                        .formatted(requestNumber).getBytes(StandardCharsets.UTF_8);
            }
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        }
    }
}
