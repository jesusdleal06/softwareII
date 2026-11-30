package co.edu.unipamplona.villadent.modules.dentists.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.dentists.domain.error.InvalidScheduleException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import co.edu.unipamplona.villadent.support.ClinicScheduleFixture;

class ScheduleClinicRulesTest {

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
    @DisplayName("A4: the Villadent hours still validate exactly as before")
    void keepsTheVilladentHours() {
        for (int day = 1; day <= 5; day++) {
            assertThat(Schedule.create(1L, day, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent()).dayOfWeek())
                    .isEqualTo(day);
            assertThat(Schedule.create(1L, day, LocalTime.of(14, 0), LocalTime.of(18, 0), ClinicScheduleFixture.villadent()).end())
                    .isEqualTo(LocalTime.of(18, 0));
        }
        assertThat(Schedule.create(1L, 7, LocalTime.of(8, 0), LocalTime.of(13, 0), ClinicScheduleFixture.villadent()).dayOfWeek())
                .isEqualTo(7);

        assertThatThrownBy(() -> Schedule.create(1L, 1, LocalTime.of(11, 0), LocalTime.of(15, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(MONDAY);
        assertThatThrownBy(() -> Schedule.create(1L, 3, LocalTime.of(7, 0), LocalTime.of(11, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(WEDNESDAY);
        assertThatThrownBy(() -> Schedule.create(1L, 7, LocalTime.of(8, 0), LocalTime.of(14, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(SUNDAY);
        assertThatThrownBy(() -> Schedule.create(1L, 6, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicScheduleFixture.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(SATURDAY_CLOSED);
    }

    @Test
    @DisplayName("A4: a clinic open on Saturday accepts Saturday windows")
    void acceptsSaturdayWhenTheClinicIsOpen() {
        ClinicSchedule saturdayOpen = new ClinicSchedule(List.of(
                new ClinicDaySchedule(6, List.of(
                        new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(13, 0))))));

        Schedule schedule = Schedule.create(1L, 6, LocalTime.of(8, 0), LocalTime.of(12, 0), saturdayOpen);

        assertThat(schedule.dayOfWeek()).isEqualTo(6);
        assertThat(schedule.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(schedule.end()).isEqualTo(LocalTime.of(12, 0));
    }

    @Test
    @DisplayName("A4: a clinic closed on Saturday still rejects Saturday windows")
    void rejectsSaturdayWhenTheClinicIsClosed() {
        assertThatThrownBy(() -> Schedule.create(
                1L, 6, LocalTime.of(8, 0), LocalTime.of(12, 0), ClinicSchedule.villadent()))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage(SATURDAY_CLOSED);
    }

    /** The same week as Villadent, with one day left without shifts. */
    private static ClinicSchedule closedOn(int closedDay) {
        List<ClinicDaySchedule> days = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            days.add(day == closedDay
                    ? new ClinicDaySchedule(day, List.of())
                    : new ClinicDaySchedule(day, List.of(
                            new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0)))));
        }
        return new ClinicSchedule(days);
    }

    @Test
    @DisplayName("A4: the closed-day message names the day the clinic really closes")
    void namesTheDayTheClinicCloses() {
        assertThatThrownBy(() -> Schedule.create(
                1L, 1, LocalTime.of(9, 0), LocalTime.of(10, 0), closedOn(1)))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage("La clínica no atiende los lunes.");
        assertThatThrownBy(() -> Schedule.create(
                1L, 7, LocalTime.of(9, 0), LocalTime.of(10, 0), closedOn(7)))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage("La clínica no atiende los domingos.");
        assertThatThrownBy(() -> Schedule.create(
                1L, 3, LocalTime.of(9, 0), LocalTime.of(10, 0), closedOn(3)))
                .isInstanceOf(InvalidScheduleException.class)
                .hasMessage("La clínica no atiende los miércoles.");
    }
}
