package co.edu.unipamplona.villadent.modules.reminders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.support.BogotaReminderPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReminderFailureRecorderTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-10-26T14:00:00Z"), ZoneId.of("America/Bogota"));

    @Mock
    private ReminderRepository reminders;

    private ReminderFailureRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new ReminderFailureRecorder(reminders, CLOCK, new BogotaReminderPolicy());
    }

    private Reminder programmed() {
        return new Reminder(9L, 7L, ReminderKind.RECORDATORIO, LocalDateTime.of(2026, 10, 26, 8, 0),
                null, ReminderStatus.PROGRAMADO, 0, null);
    }

    @Test
    void recordsTheAttemptAndSchedulesTheRetry() {
        when(reminders.findById(9L)).thenReturn(Optional.of(programmed()));
        when(reminders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        recorder.record(9L, new IllegalStateException("No se pudo enviar"));

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(saved.getValue().attempts()).isEqualTo(1);
        assertThat(saved.getValue().lastError()).isEqualTo("No se pudo enviar");
    }

    @Test
    void anEmptyErrorMessageFallsBackToTheExceptionType() {
        when(reminders.findById(9L)).thenReturn(Optional.of(programmed()));
        when(reminders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        recorder.record(9L, new IllegalStateException());

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders).save(saved.capture());
        assertThat(saved.getValue().lastError()).isEqualTo("IllegalStateException");
    }

    @Test
    void aLongErrorMessageIsTruncated() {
        when(reminders.findById(9L)).thenReturn(Optional.of(programmed()));
        when(reminders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        recorder.record(9L, new IllegalStateException("x".repeat(600)));

        ArgumentCaptor<Reminder> saved = ArgumentCaptor.forClass(Reminder.class);
        verify(reminders).save(saved.capture());
        assertThat(saved.getValue().lastError()).hasSize(500);
    }

    @Test
    void anUnknownReminderIsIgnored() {
        when(reminders.findById(9L)).thenReturn(Optional.empty());

        assertThatCode(() -> recorder.record(9L, new IllegalStateException("x")))
                .doesNotThrowAnyException();

        verify(reminders, never()).save(any());
    }

    @Test
    void aReminderThatIsNoLongerProgrammedIsNotOverwritten() {
        when(reminders.findById(9L)).thenReturn(Optional.of(new Reminder(
                9L, 7L, ReminderKind.RECORDATORIO, LocalDateTime.of(2026, 10, 26, 8, 0), LocalDateTime.now(CLOCK),
                ReminderStatus.ENVIADO, 1, null)));

        recorder.record(9L, new IllegalStateException("x"));

        verify(reminders, never()).save(any());
    }
}
