package co.edu.unipamplona.villadent.modules.reminders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetReminderAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.ReminderAppointment;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.CancelReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * A clinic picks its own zone and its own reminder times: a morning appointment is
 * reminded at 19:00 the day before and an afternoon one at 09:00 the same day, both
 * in the clinic's local time, which the test also checks in UTC.
 */
class ClinicReminderTimesTest {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    private static final LocalDate DAY = LocalDate.of(2026, 10, 26);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-20T15:00:00Z"), ZoneId.of("UTC"));

    private static final ClinicReminderPolicyPort POLICY = new ClinicReminderPolicyPort() {
        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public ZoneId zone() {
            return MEXICO;
        }

        @Override
        public LocalTime dayBefore() {
            return LocalTime.of(19, 0);
        }

        @Override
        public LocalTime sameDay() {
            return LocalTime.of(9, 0);
        }

        @Override
        public boolean hasConfirmationTemplate() {
            return false;
        }
    };

    private final GetReminderAppointmentUseCase appointments = mock(GetReminderAppointmentUseCase.class);
    private final ReminderRepository reminders = mock(ReminderRepository.class);
    private final ReminderDispatcher dispatcher = mock(ReminderDispatcher.class);
    private final CancelReminderUseCase cancelReminder = mock(CancelReminderUseCase.class);

    private ScheduleReminderService service;

    @BeforeEach
    void setUp() {
        service = new ScheduleReminderService(
                appointments, reminders, dispatcher, Runnable::run, cancelReminder, CLOCK, POLICY);
        when(reminders.findProgrammedByAppointmentId(any())).thenReturn(List.of());
        when(reminders.save(any())).thenAnswer(invocation -> {
            Reminder reminder = invocation.getArgument(0);
            return new Reminder(9L, reminder.appointmentId(), reminder.kind(), reminder.scheduledFor(),
                    null, ReminderStatus.PROGRAMADO, 0, null);
        });
    }

    @Test
    @DisplayName("CP-RF14-09: a Mexico City clinic reminds at 19:00 clinic time the day before")
    void morningAppointmentUsesClinicZoneAndTime() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(LocalTime.of(9, 0))));

        service.schedule(7L);

        LocalDateTime scheduled = savedScheduledFor();
        assertThat(scheduled).isEqualTo(LocalDateTime.of(2026, 10, 25, 19, 0));
        assertThat(scheduled.atZone(MEXICO).toInstant())
                .isEqualTo(Instant.parse("2026-10-26T01:00:00Z"));
    }

    @Test
    @DisplayName("CP-RF14-09: a Mexico City clinic reminds at 09:00 clinic time the same day")
    void afternoonAppointmentUsesClinicZoneAndTime() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(LocalTime.of(15, 0))));

        service.schedule(7L);

        LocalDateTime scheduled = savedScheduledFor();
        assertThat(scheduled).isEqualTo(LocalDateTime.of(2026, 10, 26, 9, 0));
        assertThat(scheduled.atZone(MEXICO).toInstant())
                .isEqualTo(Instant.parse("2026-10-26T15:00:00Z"));
    }

    private LocalDateTime savedScheduledFor() {
        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        org.mockito.Mockito.verify(reminders).save(saved.capture());
        return saved.getValue().scheduledFor();
    }

    private static ReminderAppointment view(LocalTime time) {
        return new ReminderAppointment(
                7L, "VD-1001", "Ana María Rueda", "3001234567",
                "Dra. Laura Villamizar", "Limpieza", DAY, time, true, true, null);
    }
}
