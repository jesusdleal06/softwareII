package co.edu.unipamplona.villadent.modules.dentists.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.dentists.domain.error.InvalidDentistDataException;
import co.edu.unipamplona.villadent.modules.dentists.domain.error.InvalidScheduleException;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import co.edu.unipamplona.villadent.support.ClinicScheduleFixture;

class DentistTest {

    /** The clinic working hours (S1), as the patient reads them. */
    private static final String SATURDAY_CLOSED = "La clínica no atiende los sábados.";
    private static final String OUTSIDE_HOURS_HEADER = "El horario debe quedar dentro de la jornada de la clínica: ";

    /** The message names the clinic's own window for that day, not another clinic's. */
    private static String outsideHours(String day, String windows) {
        return OUTSIDE_HOURS_HEADER + day + " " + windows + ".";
    }

    private static final String MONDAY = outsideHours("lunes", "08:00-12:00 y 14:00-18:00");
    private static final String WEDNESDAY = outsideHours("miércoles", "08:00-12:00 y 14:00-18:00");
    private static final String SUNDAY = outsideHours("domingo", "08:00-13:00");

    @Test
    void rejectsABlankDentistName() {
        assertThatThrownBy(() -> Dentist.create(" ", "Ortodoncia", null))
                .isInstanceOf(InvalidDentistDataException.class);
    }

    @Test
    void normalizesTheNameAndSpecialty() {
        Dentist dentist = Dentist.create("  Laura   Villamizar ", " Odontología  general ", null);

        assertThat(dentist.name()).isEqualTo("Laura Villamizar");
        assertThat(dentist.specialty()).isEqualTo("Odontología general");
    }

    @Test
    void rejectsAScheduleThatEndsBeforeItStarts() {
        assertThatThrownBy(() -> Schedule.create(1L, 1, LocalTime.of(12, 0), LocalTime.of(8, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage("La hora de fin debe ser posterior a la hora de inicio.");
    }

    @Test
    void rejectsAnOutOfRangeDay() {
        assertThatThrownBy(() -> Schedule.create(1L, 0, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage("El día de la semana debe estar entre 1 y 7.");
    }

    @Test
    void rejectsAScheduleWithoutADentist() {
        assertThatThrownBy(() -> Schedule.create(null, 1, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage("El odontólogo del horario es obligatorio.");
    }

    @Test
    void acceptsTheWeekdayShifts() {
        for (int day = 1; day <= 5; day++) {
            Schedule morning = Schedule.create(1L, day, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent());
            Schedule afternoon = Schedule.create(1L, day, LocalTime.of(14, 0), LocalTime.of(18, 0), ClinicScheduleFixture.villadent());

            assertThat(morning.dayOfWeek()).isEqualTo(day);
            assertThat(afternoon.end()).isEqualTo(LocalTime.of(18, 0));
        }
    }

    @Test
    void rejectsAWeekdayWindowAcrossTheLunchBreak() {
        assertThatThrownBy(() -> Schedule.create(1L, 1, LocalTime.of(11, 0), LocalTime.of(15, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(MONDAY);
    }

    @Test
    void rejectsAWeekdayWindowBeforeOpening() {
        assertThatThrownBy(() -> Schedule.create(1L, 3, LocalTime.of(7, 0), LocalTime.of(11, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(WEDNESDAY);
    }

    @Test
    void rejectsAWeekdayWindowAfterClosing() {
        assertThatThrownBy(() -> Schedule.create(1L, 1, LocalTime.of(16, 0), LocalTime.of(18, 30), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(MONDAY);
    }

    @Test
    void acceptsTheSundayMorningWindow() {
        Schedule sunday = Schedule.create(1L, 7, LocalTime.of(8, 0), LocalTime.of(13, 0), ClinicScheduleFixture.villadent());

        assertThat(sunday.dayOfWeek()).isEqualTo(7);
        assertThat(sunday.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(sunday.end()).isEqualTo(LocalTime.of(13, 0));
    }

    @Test
    void rejectsASundayWindowAfterOnePm() {
        assertThatThrownBy(() -> Schedule.create(1L, 7, LocalTime.of(8, 0), LocalTime.of(14, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(SUNDAY);
    }

    @Test
    void rejectsASaturdaySchedule() {
        assertThatThrownBy(() -> Schedule.create(1L, 6, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(SATURDAY_CLOSED);
    }

    @Test
    void createsAValidSchedule() {
        Schedule schedule = Schedule.create(1L, 1, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent());

        assertThat(schedule.dayOfWeek()).isEqualTo(1);
        assertThat(schedule.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(schedule.isActive()).isTrue();
    }
}
