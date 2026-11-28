package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReminderTimesTest {

    @Test
    @DisplayName("A clinic without configuration uses 18:00 the day before and 08:00 the same day")
    void defaultsAreVilladentTimes() {
        ReminderTimes defaults = ReminderTimes.defaults();

        assertThat(defaults.dayBefore()).isEqualTo(LocalTime.of(18, 0));
        assertThat(defaults.sameDay()).isEqualTo(LocalTime.of(8, 0));
    }

    @Test
    @DisplayName("Both reminder times are mandatory")
    void rejectsMissingTimes() {
        assertThatThrownBy(() -> new ReminderTimes(null, LocalTime.of(8, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Las horas de los recordatorios son obligatorias.");
        assertThatThrownBy(() -> new ReminderTimes(LocalTime.of(18, 0), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
