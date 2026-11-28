package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClinicScheduleTest {

    @Test
    @DisplayName("CP-RF14-08: a clinic open on Saturday accepts Saturday windows")
    void acceptsSaturdayWindowsWhenTheClinicOpensOnSaturday() {
        ClinicSchedule schedule = new ClinicSchedule(List.of(
                new ClinicDaySchedule(6, List.of(
                        new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(13, 0))))));

        assertThat(schedule.isOpenOn(6)).isTrue();
        assertThat(schedule.allows(6, LocalTime.of(8, 0), LocalTime.of(12, 0))).isTrue();
        assertThat(schedule.allows(6, LocalTime.of(9, 0), LocalTime.of(13, 0))).isTrue();
    }

    @Test
    @DisplayName("CP-RF14-08: a clinic closed on Saturday rejects Saturday windows")
    void rejectsSaturdayWindowsWhenTheClinicIsClosedOnSaturday() {
        ClinicSchedule schedule = ClinicSchedule.villadent();

        assertThat(schedule.isOpenOn(6)).isFalse();
        assertThat(schedule.allows(6, LocalTime.of(8, 0), LocalTime.of(12, 0))).isFalse();
    }
}
