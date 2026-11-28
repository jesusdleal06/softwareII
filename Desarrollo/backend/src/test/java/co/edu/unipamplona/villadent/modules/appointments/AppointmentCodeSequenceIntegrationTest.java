package co.edu.unipamplona.villadent.modules.appointments;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.AppointmentRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
class AppointmentCodeSequenceIntegrationTest {

    @Autowired
    private AppointmentRepository appointments;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private JdbcTemplate db;

    private String next() {
        return TenantContext.callWith(1L, () -> transactions.execute(s -> appointments.nextCode()));
    }

    @Test
    @DisplayName("Appointment codes keep every digit past 9999")
    void doesNotTruncate() {
        db.update("UPDATE clinicas SET siguiente_cita = 10000 WHERE id_clinica = 1");

        assertThat(next()).isEqualTo("VD-10000");
    }

    @Test
    @DisplayName("A rolled back booking does not consume an appointment code")
    void rollbackReturnsTheCode() {
        db.update("UPDATE clinicas SET siguiente_cita = 2000 WHERE id_clinica = 1");

        TenantContext.runWith(1L, () -> transactions.executeWithoutResult(s -> {
            appointments.nextCode();
            s.setRollbackOnly();
        }));

        assertThat(next()).isEqualTo("VD-2000");
    }
}
