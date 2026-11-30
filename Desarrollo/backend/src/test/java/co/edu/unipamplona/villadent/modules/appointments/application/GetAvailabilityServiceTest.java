package co.edu.unipamplona.villadent.modules.appointments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.appointments.domain.model.Appointment;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentOrigin;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentStatus;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetAvailabilityUseCase.AvailabilityQuery;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.AppointmentRepository;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.ClinicZonePort;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.DentistResult;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.FindDentistUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ListSchedulesUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ScheduleResult;
import co.edu.unipamplona.villadent.modules.procedures.domain.ports.drivers.FindProcedureUseCase;
import co.edu.unipamplona.villadent.modules.procedures.domain.ports.drivers.ProcedureResult;
import co.edu.unipamplona.villadent.support.ClinicScheduleFixture;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GetAvailabilityServiceTest {

    private static final long CLINIC_ID = 1L;
    private static final long DENTIST_ID = 1L;
    private static final long PROCEDURE_ID = 2L;
    private static final LocalDate MONDAY = LocalDate.of(2026, 10, 26);
    private static final LocalDate SUNDAY = LocalDate.of(2026, 11, 1);
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-10-23T12:00:00Z"), ZoneId.of("America/Bogota"));

    private final FindDentistUseCase dentists = org.mockito.Mockito.mock(FindDentistUseCase.class);
    private final ListSchedulesUseCase schedules = org.mockito.Mockito.mock(ListSchedulesUseCase.class);
    private final FindProcedureUseCase procedures = org.mockito.Mockito.mock(FindProcedureUseCase.class);
    private final AppointmentRepository appointments = org.mockito.Mockito.mock(AppointmentRepository.class);
    private final GetClinicScheduleUseCase clinicSchedules =
            org.mockito.Mockito.mock(GetClinicScheduleUseCase.class);
    private final ClinicZonePort zones = () -> ZoneId.of("America/Bogota");

    private final GetAvailabilityService service = new GetAvailabilityService(
            dentists, procedures, appointments, CLOCK, zones,
            new EffectiveAvailability(schedules, clinicSchedules, () -> CLINIC_ID));

    @Test
    void excludesTheSlotOfAnOccupyingAppointment() {
        givenAnActiveDentistAndProcedure();
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 1, LocalTime.of(8, 0), LocalTime.of(12, 0), true)));
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(ClinicScheduleFixture.villadent());
        when(appointments.findByDentistIdAndDate(DENTIST_ID, MONDAY)).thenReturn(List.of(
                new Appointment(
                        null,
                        "VD-0001",
                        9L,
                        DENTIST_ID,
                        PROCEDURE_ID,
                        MONDAY,
                        LocalTime.of(10, 0),
                        30,
                        AppointmentStatus.CONFIRMADA,
                        AppointmentOrigin.WEB,
                        "hash")));

        var result = service.get(new AvailabilityQuery(DENTIST_ID, MONDAY, PROCEDURE_ID));

        assertThat(result.slots()).contains(LocalTime.of(8, 0), LocalTime.of(10, 30));
        assertThat(result.slots()).doesNotContain(LocalTime.of(10, 0));
    }

    @Test
    void rejectsAnInactiveDentist() {
        when(dentists.findById(DENTIST_ID)).thenReturn(Optional.of(
                new DentistResult(DENTIST_ID, "Dra. Laura Villamizar", "Odontología general", null, false)));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> service.get(new AvailabilityQuery(DENTIST_ID, MONDAY, PROCEDURE_ID)))
                .isInstanceOf(co.edu.unipamplona.villadent.shared.error.NotFoundException.class)
                .hasMessage("No se encontró el odontólogo.");
    }

    @Test
    void offersNoSlotsWhenTheDentistWindowFallsOutsideTheClinicShifts() {
        givenAnActiveDentistAndProcedure();
        // Legacy V7 row: Sunday morning, while the clinic now closes on Sunday.
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 7, LocalTime.of(8, 0), LocalTime.of(13, 0), true)));
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(clinicMorningsOnly());

        var result = service.get(new AvailabilityQuery(DENTIST_ID, SUNDAY, PROCEDURE_ID));

        assertThat(result.slots()).isEmpty();
    }

    @Test
    void offersOnlyTheOverlapBetweenTheDentistWindowAndTheClinicShift() {
        givenAnActiveDentistAndProcedure();
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 1, LocalTime.of(7, 0), LocalTime.of(9, 0), true)));
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(clinicMorningsOnly());

        var result = service.get(new AvailabilityQuery(DENTIST_ID, MONDAY, PROCEDURE_ID));

        assertThat(result.slots()).containsExactly(LocalTime.of(8, 0), LocalTime.of(8, 30));
    }

    @Test
    void keepsTheVilladentSlotsWhenTheDentistRowFitsInsideTheClinicHours() {
        givenAnActiveDentistAndProcedure();
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 1, LocalTime.of(8, 0), LocalTime.of(12, 0), true)));
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(ClinicScheduleFixture.villadent());

        var result = service.get(new AvailabilityQuery(DENTIST_ID, MONDAY, PROCEDURE_ID));

        assertThat(result.slots()).containsExactly(
                LocalTime.of(8, 0),
                LocalTime.of(8, 30),
                LocalTime.of(9, 0),
                LocalTime.of(9, 30),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                LocalTime.of(11, 0),
                LocalTime.of(11, 30));
    }

    @Test
    void offersNoSlotsWhenTheDentistHasNoRowOnThatDay() {
        givenAnActiveDentistAndProcedure();
        // The clinic is open on Sunday, but this dentist works only on Monday.
        when(schedules.listByDentist(DENTIST_ID)).thenReturn(List.of(
                new ScheduleResult(1L, DENTIST_ID, 1, LocalTime.of(8, 0), LocalTime.of(12, 0), true)));
        when(clinicSchedules.getSchedule(CLINIC_ID)).thenReturn(ClinicScheduleFixture.villadent());

        var result = service.get(new AvailabilityQuery(DENTIST_ID, SUNDAY, PROCEDURE_ID));

        assertThat(result.slots()).isEmpty();
    }

    private void givenAnActiveDentistAndProcedure() {
        when(dentists.findById(DENTIST_ID)).thenReturn(Optional.of(
                new DentistResult(DENTIST_ID, "Dra. Laura Villamizar", "Odontología general", null, true)));
        when(procedures.findById(PROCEDURE_ID)).thenReturn(Optional.of(
                new ProcedureResult(PROCEDURE_ID, "Limpieza", 30, true)));
    }

    /** Monday to Friday, mornings only: the clinic moved away from the afternoon shift. */
    private static ClinicSchedule clinicMorningsOnly() {
        List<ClinicDaySchedule> days = new ArrayList<>();
        for (int day = 1; day <= 5; day++) {
            days.add(new ClinicDaySchedule(day, List.of(
                    new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0)))));
        }
        return new ClinicSchedule(days);
    }
}
