package co.edu.unipamplona.villadent.modules.reminders.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.DueReminderReader;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

class ReminderSchedulerTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-10-26T14:00:00Z"), ZoneId.of("UTC"));

    @Test
    void pollProcessesEachClinicInItsOwnContext() {
        List<Long> processed = new CopyOnWriteArrayList<>();
        SendDueRemindersUseCase sendDue = () -> {
            processed.add(TenantContext.requireClinicId());
            return 2;
        };
        ReminderScheduler scheduler =
                new ReminderScheduler(sendDue, now -> List.of(1L, 2L), CLOCK);

        scheduler.poll();

        assertThat(processed).containsExactly(1L, 2L);
        assertThat(TenantContext.currentClinicId()).isEmpty();
    }

    @Test
    void aFailingClinicDoesNotStopTheOthers() {
        List<Long> processed = new CopyOnWriteArrayList<>();
        SendDueRemindersUseCase sendDue = () -> {
            long clinicId = TenantContext.requireClinicId();
            if (clinicId == 1L) {
                throw new IllegalStateException("broken credentials");
            }
            processed.add(clinicId);
            return 1;
        };
        ReminderScheduler scheduler =
                new ReminderScheduler(sendDue, now -> List.of(1L, 2L), CLOCK);

        assertThatCode(scheduler::poll).doesNotThrowAnyException();
        assertThat(processed).containsExactly(2L);
    }

    @Test
    void pollSwallowsAReaderFailure() {
        DueReminderReader failingReader = now -> {
            throw new IllegalStateException("pool down");
        };
        ReminderScheduler scheduler = new ReminderScheduler(() -> 0, failingReader, CLOCK);

        assertThatCode(scheduler::poll).doesNotThrowAnyException();
    }

    @Test
    void pollWithNoDueClinicDoesNothing() {
        ReminderScheduler scheduler = new ReminderScheduler(() -> {
            throw new AssertionError("must not run");
        }, now -> List.of(), CLOCK);

        assertThatCode(scheduler::poll).doesNotThrowAnyException();
    }
}
