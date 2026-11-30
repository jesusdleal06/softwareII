package co.edu.unipamplona.villadent.modules.appointments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.appointments.domain.error.ClinicClosedException;
import co.edu.unipamplona.villadent.modules.appointments.domain.error.OutsideClinicHoursException;
import co.edu.unipamplona.villadent.modules.appointments.domain.error.SlotTakenException;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.Appointment;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ListSchedulesUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ScheduleResult;
import co.edu.unipamplona.villadent.shared.error.DomainException;
import co.edu.unipamplona.villadent.support.ClinicScheduleFixture;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The single decision every write path shares: which rejection a time that cannot be
 * booked answers. Three different causes must keep three different codes and wordings.
 */
class EffectiveAvailabilityTest {

    private static final long CLINIC_ID = 1L;
    private static final long DENTIST_ID = 1L;
    private static final LocalDate MONDAY = LocalDate.of(2026, 10, 26);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 10, 31);

    private final ListSchedulesUseCase schedules = mock(ListSchedulesUseCase.class);
    private final GetClinicScheduleUseCase clinicSchedules = mock(GetClinicScheduleUseCase.class);
    private final EffectiveAvailability availability =
            new EffectiveAvailability(schedules, clinicSchedules, () -> CLINIC_ID);

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "2026-10-26, lunes",
        "2026-10-27, martes",
        "2026-10-28, miércoles",
        "2026-10-29, jueves",
        "2026-10-30, viernes",
        "2026-10-31, sábados",
        "2026-11-01, domingos"
    })
    @DisplayName("CP-RF07-05: a day with no clinic shifts is rejected as CLINIC_CLOSED naming that weekday")
    void closedDayRejectionNamesTheWeekday(LocalDate date, String weekday) {
        when(clinicSchedules.getSchedule(CLINIC_ID))
                .thenReturn(openOnlyOnAnotherDay(date.getDayOfWeek().getValue()));
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of());

        EffectiveAvailability.DayAvailability day = availability.dayFor(DENTIST_ID, date);
        DomainException rejection = day.rejection(LocalTime.of(9, 0), Appointment.PUBLIC_CONFLICT);

        assertThat(rejection).isInstanceOf(ClinicClosedException.class);
        assertThat(rejection.getErrorCode()).isEqualTo("CLINIC_CLOSED");
        assertThat(rejection.getStatus()).isEqualTo(409);
        assertThat(rejection.getMessage())
                .isEqualTo("La clínica no abre los " + weekday + ". Elige otro día.");
    }

    @Test
    @DisplayName("CP-RF07-05: a day with no clinic shifts offers no window to the availability")
    void closedDayOffersNoWindows() {
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(ClinicScheduleFixture.villadent());
        // A dentist row of that day cannot make the clinic open: Saturday has no shifts.
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 6, LocalTime.of(8, 0), LocalTime.of(12, 0), true)));

        assertThat(availability.windowsFor(DENTIST_ID, SATURDAY)).isEmpty();
    }

    @Test
    @DisplayName("CP-RF07-04: an hour outside the shifts of an open day still answers OUTSIDE_CLINIC_HOURS")
    void outsideTheClinicShiftsStillAnswersOutsideClinicHours() {
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(ClinicScheduleFixture.villadent());
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 1, LocalTime.of(19, 0), LocalTime.of(20, 0), true)));

        DomainException rejection = availability.dayFor(DENTIST_ID, MONDAY)
                .rejection(LocalTime.of(19, 0), Appointment.STAFF_CONFLICT);

        assertThat(rejection).isInstanceOf(OutsideClinicHoursException.class);
        assertThat(rejection.getErrorCode()).isEqualTo("OUTSIDE_CLINIC_HOURS");
        assertThat(rejection.getMessage())
                .isEqualTo(ClinicScheduleFixture.outsideClinicHoursMessage(MONDAY));
    }

    @Test
    @DisplayName("CP-RF07-03: a taken slot inside the clinic shifts still answers SLOT_TAKEN")
    void takenSlotStillAnswersSlotTaken() {
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(ClinicScheduleFixture.villadent());
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 1, LocalTime.of(8, 0), LocalTime.of(10, 0), true)));

        DomainException rejection = availability.dayFor(DENTIST_ID, MONDAY)
                .rejection(LocalTime.of(9, 0), Appointment.STAFF_CONFLICT);

        assertThat(rejection).isInstanceOf(SlotTakenException.class);
        assertThat(rejection.getErrorCode()).isEqualTo("SLOT_TAKEN");
        assertThat(rejection.getMessage()).isEqualTo(Appointment.STAFF_CONFLICT);
    }

    /** The clinic opens that weekday only, so every other weekday has no shifts at all. */
    private static ClinicSchedule openOnlyOnAnotherDay(int dayOfWeek) {
        int otherDay = dayOfWeek % 7 + 1;
        return new ClinicSchedule(List.of(new ClinicDaySchedule(otherDay, List.of(
                new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0))))));
    }
}
