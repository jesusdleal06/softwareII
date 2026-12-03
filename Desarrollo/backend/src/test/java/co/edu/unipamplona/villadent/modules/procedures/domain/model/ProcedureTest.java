package co.edu.unipamplona.villadent.modules.procedures.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.procedures.domain.error.InvalidProcedureDataException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProcedureTest {

    @Test
    @DisplayName("accepts any whole duration between 5 and 480 minutes")
    void acceptsAnyDurationInsideTheRange() {
        for (int duration : new int[] {5, 20, 30, 45, 60, 90, 480}) {
            assertThat(Procedure.create("Procedimiento", duration).durationMinutes()).isEqualTo(duration);
        }
    }

    @Test
    @DisplayName("CP-RF12-02: a duration outside 5 to 480 minutes is rejected")
    void rejectsADurationOutsideTheRange() {
        for (int duration : new int[] {0, 4, 481}) {
            assertThatThrownBy(() -> Procedure.create("Procedimiento", duration))
                    .isInstanceOf(InvalidProcedureDataException.class)
                    .hasMessage("La duración del procedimiento debe estar entre 5 y 480 minutos.");
        }
    }

    @Test
    @DisplayName("CP-RF12-02: a 20-minute procedure is accepted, the prototype menu is gone")
    void acceptsTwentyMinutes() {
        assertThat(Procedure.create("Revisión", 20).durationMinutes()).isEqualTo(20);
    }

    @Test
    @DisplayName("rejects a blank name")
    void rejectsABlankName() {
        assertThatThrownBy(() -> Procedure.create(" ", 30))
                .isInstanceOf(InvalidProcedureDataException.class);
    }
}
