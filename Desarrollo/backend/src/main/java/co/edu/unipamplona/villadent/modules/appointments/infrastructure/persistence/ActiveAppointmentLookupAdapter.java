package co.edu.unipamplona.villadent.modules.appointments.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.AppointmentRepository;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.ClinicZonePort;
import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivers.FindPatientUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.ActiveAppointmentLookup;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Repository;

/**
 * Answers the verification module with the same rule the booking enforces: an active
 * appointment of the patient from today on, in the clinic's own time zone.
 */
@Repository
public class ActiveAppointmentLookupAdapter implements ActiveAppointmentLookup {

    private final FindPatientUseCase patients;
    private final AppointmentRepository appointments;
    private final ClinicZonePort zones;
    private final Clock clock;

    public ActiveAppointmentLookupAdapter(
            FindPatientUseCase patients,
            AppointmentRepository appointments,
            ClinicZonePort zones,
            Clock clock) {
        this.patients = patients;
        this.appointments = appointments;
        this.zones = zones;
        this.clock = clock;
    }

    @Override
    public boolean hasActiveAppointment(String phone) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), zones.zone());
        return patients.findByPhone(phone)
                .map(patient -> appointments.countActiveByPatientFrom(patient.id(), today) > 0)
                .orElse(false);
    }
}
