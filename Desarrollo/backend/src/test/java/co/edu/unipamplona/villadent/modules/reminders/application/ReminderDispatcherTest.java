package co.edu.unipamplona.villadent.modules.reminders.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReminderDispatcherTest {

    @Mock
    private ReminderDeliveryService delivery;

    @Mock
    private ReminderFailureRecorder failures;

    private ReminderDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new ReminderDispatcher(delivery, failures);
    }

    @Test
    void aSuccessfulDeliveryRecordsNothing() {
        dispatcher.dispatch(9L);

        verify(delivery).deliver(9L);
        verifyNoInteractions(failures);
    }

    @Test
    void aFailureIsRecordedAndDoesNotEscape() {
        IllegalStateException failure = new IllegalStateException("sin WhatsApp");
        doThrow(failure).when(delivery).deliver(9L);

        assertThatCode(() -> dispatcher.dispatch(9L)).doesNotThrowAnyException();

        verify(failures).record(9L, failure);
    }
}
