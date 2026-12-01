package co.edu.unipamplona.villadent.modules.reminders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetReminderAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.ReminderAppointment;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.CancelReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.support.BogotaReminderPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScheduleReminderServiceTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-10-20T15:00:00Z"), ZoneId.of("America/Bogota"));
    private static final LocalDate DAY = LocalDate.of(2026, 10, 26);

    @Mock
    private GetReminderAppointmentUseCase appointments;

    @Mock
    private ReminderRepository reminders;

    @Mock
    private ReminderDispatcher dispatcher;

    @Mock
    private CancelReminderUseCase cancelReminder;

    private ScheduleReminderService service;

    @BeforeEach
    void setUp() {
        service = new ScheduleReminderService(
                appointments, reminders, dispatcher, Runnable::run, cancelReminder, CLOCK,
                policy(true));
    }

    private static ClinicReminderPolicyPort policy(boolean hasConfirmationTemplate) {
        return new ClinicReminderPolicyPort() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public ZoneId zone() {
                return BogotaReminderPolicy.ZONE;
            }

            @Override
            public LocalTime dayBefore() {
                return BogotaReminderPolicy.DAY_BEFORE;
            }

            @Override
            public LocalTime sameDay() {
                return BogotaReminderPolicy.SAME_DAY;
            }

            @Override
            public boolean hasConfirmationTemplate() {
                return hasConfirmationTemplate;
            }
        };
    }

    private ReminderAppointment view(boolean active, boolean future) {
        return new ReminderAppointment(
                7L, "VD-1001", "Ana María Rueda", "3001234567", "Dra. Laura Villamizar",
                "Limpieza", DAY, LocalTime.of(9, 0), active, future, null);
    }

    private static java.util.function.Function<Reminder, Reminder> withIdsFrom(AtomicLong ids) {
        return reminder -> {
            if (reminder.id() != null) {
                return reminder;
            }
            return new Reminder(ids.incrementAndGet(), reminder.appointmentId(), reminder.kind(),
                    reminder.scheduledFor(), reminder.sentAt(), reminder.status(),
                    reminder.attempts(), reminder.lastError());
        };
    }

    @Test
    void aMissingAppointmentCancelsAnyProgrammedReminder() {
        when(appointments.find(7L)).thenReturn(Optional.empty());

        service.schedule(7L);

        verify(cancelReminder).cancel(7L);
        verify(reminders, never()).save(any());
    }

    @Test
    void anInactiveAppointmentCancelsTheReminder() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(false, true)));

        service.schedule(7L);

        verify(cancelReminder).cancel(7L);
        verify(reminders, never()).save(any());
    }

    @Test
    void aPastAppointmentCancelsTheReminder() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(true, false)));

        service.schedule(7L);

        verify(cancelReminder).cancel(7L);
    }

    @Test
    void aFutureAppointmentSchedulesAConfirmationAndAReminder() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(true, true)));
        when(reminders.findProgrammedByAppointmentId(7L)).thenReturn(List.of());
        AtomicLong ids = new AtomicLong(8);
        when(reminders.save(any())).thenAnswer(invocation ->
                withIdsFrom(ids).apply(invocation.getArgument(0)));

        service.schedule(7L);

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders, times(2)).save(saved.capture());
        List<Reminder> all = saved.getAllValues();
        assertThat(all).extracting(Reminder::kind)
                .containsExactly(ReminderKind.CONFIRMACION, ReminderKind.RECORDATORIO);
        assertThat(all.get(0).scheduledFor()).isEqualTo(LocalDateTime.of(2026, 10, 20, 10, 0));
        assertThat(all.get(1).scheduledFor()).isEqualTo(LocalDateTime.of(2026, 10, 25, 18, 0));
        verify(dispatcher).dispatch(9L);
        verify(dispatcher, never()).dispatch(10L);
    }

    @Test
    void anExistingProgrammedReminderIsCancelledBeforeSchedulingAgain() {
        Reminder confirmation = new Reminder(
                3L, 7L, ReminderKind.CONFIRMACION, LocalDateTime.of(2026, 10, 20, 10, 0),
                null, ReminderStatus.PROGRAMADO, 0, null);
        Reminder reminder = new Reminder(
                4L, 7L, ReminderKind.RECORDATORIO, LocalDateTime.of(2026, 10, 25, 18, 0),
                null, ReminderStatus.PROGRAMADO, 0, null);
        when(appointments.find(7L)).thenReturn(Optional.of(view(true, true)));
        when(reminders.findProgrammedByAppointmentId(7L)).thenReturn(List.of(confirmation, reminder));
        AtomicLong ids = new AtomicLong(8);
        when(reminders.save(any())).thenAnswer(invocation ->
                withIdsFrom(ids).apply(invocation.getArgument(0)));

        service.schedule(7L);

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders, times(4)).save(saved.capture());
        List<Reminder> all = saved.getAllValues();
        assertThat(all.get(0).status()).isEqualTo(ReminderStatus.CANCELADO);
        assertThat(all.get(1).status()).isEqualTo(ReminderStatus.CANCELADO);
        assertThat(all.get(2).kind()).isEqualTo(ReminderKind.CONFIRMACION);
        assertThat(all.get(3).kind()).isEqualTo(ReminderKind.RECORDATORIO);
        verify(reminders).flush();
        verify(dispatcher).dispatch(9L);
    }

    @Test
    void anAlreadyDueReminderSendsOnlyTheConfirmation() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(true, true)));
        when(reminders.findProgrammedByAppointmentId(7L)).thenReturn(List.of());
        AtomicLong ids = new AtomicLong(8);
        when(reminders.save(any())).thenAnswer(invocation ->
                withIdsFrom(ids).apply(invocation.getArgument(0)));
        ScheduleReminderService dueService = new ScheduleReminderService(
                appointments, reminders, dispatcher, Runnable::run, cancelReminder,
                Clock.fixed(Instant.parse("2026-10-26T14:00:00Z"), ZoneId.of("America/Bogota")),
                policy(true));

        dueService.schedule(7L);

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders).save(saved.capture());
        assertThat(saved.getValue().kind()).isEqualTo(ReminderKind.CONFIRMACION);
        assertThat(saved.getValue().scheduledFor()).isEqualTo(LocalDateTime.of(2026, 10, 26, 9, 0));
        verify(dispatcher).dispatch(9L);
    }

    @Test
    void aClinicWithoutConfirmationTemplateSchedulesOnlyTheReminder() {
        when(appointments.find(7L)).thenReturn(Optional.of(view(true, true)));
        when(reminders.findProgrammedByAppointmentId(7L)).thenReturn(List.of());
        when(reminders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ScheduleReminderService noTemplate = new ScheduleReminderService(
                appointments, reminders, dispatcher, Runnable::run, cancelReminder, CLOCK,
                policy(false));

        noTemplate.schedule(7L);

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders).save(saved.capture());
        assertThat(saved.getValue().kind()).isEqualTo(ReminderKind.RECORDATORIO);
        assertThat(saved.getValue().scheduledFor()).isEqualTo(LocalDateTime.of(2026, 10, 25, 18, 0));
        verify(dispatcher, never()).dispatch(any());
    }
}
