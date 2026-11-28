package co.edu.unipamplona.villadent.modules.appointments;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentOrigin;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.BookAppointmentUseCase;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The appointment code comes from {@code clinicas.siguiente_cita}, incremented by a
 * single UPDATE per booking, so two bookings of the same clinic can never share it.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
class AppointmentCodeConcurrencyIntegrationTest {

    private static final int BOOKINGS = 6;
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Autowired
    private BookAppointmentUseCase bookAppointment;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Concurrent bookings of one clinic never receive a duplicate appointment code")
    void concurrentBookingsNeverShareACode() throws Exception {
        long clinicId = TenantTestSupport.createClinic(
                jdbcTemplate, "codigo-" + UUID.randomUUID(), "Clínica Código", true);
        jdbcTemplate.update(
                "UPDATE clinicas SET prefijo_cita = 'CB', siguiente_cita = 2000 WHERE id_clinica = ?",
                clinicId);
        long dentistId = TenantTestSupport.createDentist(jdbcTemplate, clinicId, "Dra. Código");
        TenantTestSupport.createDentistSchedule(jdbcTemplate, clinicId, dentistId);
        long procedureId = TenantTestSupport.createProcedure(jdbcTemplate, clinicId, "Limpieza", 30);
        TenantTestSupport.linkProcedure(jdbcTemplate, clinicId, procedureId, dentistId);

        LocalDate day = LocalDate.now(BOGOTA).plusWeeks(2)
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        List<String> phones = new ArrayList<>();
        for (int i = 0; i < BOOKINGS; i++) {
            phones.add(TenantTestSupport.uniquePhone());
        }

        ExecutorService pool = Executors.newFixedThreadPool(BOOKINGS);
        try {
            List<Callable<String>> bookings = new ArrayList<>();
            for (int i = 0; i < BOOKINGS; i++) {
                String phone = phones.get(i);
                LocalTime time = LocalTime.of(8, 0).plusMinutes(30L * i);
                bookings.add(() -> {
                    TenantContext.set(clinicId);
                    try {
                        return bookAppointment.book(new BookAppointmentUseCase.BookAppointmentCommand(
                                "Paciente " + phone, phone, dentistId, procedureId,
                                day, time, AppointmentOrigin.MANUAL, null)).code();
                    } finally {
                        TenantContext.clear();
                    }
                });
            }
            List<String> codes = new ArrayList<>();
            for (Future<String> result : pool.invokeAll(bookings)) {
                codes.add(result.get());
            }

            assertThat(codes).doesNotHaveDuplicates().hasSize(BOOKINGS);
            assertThat(codes).allMatch(code -> code.matches("CB-\\d{4}"));
        } finally {
            pool.shutdownNow();
        }

        Integer nextValue = jdbcTemplate.queryForObject(
                "SELECT siguiente_cita FROM clinicas WHERE id_clinica = ?", Integer.class, clinicId);
        assertThat(nextValue).isEqualTo(2000 + BOOKINGS);
    }
}
