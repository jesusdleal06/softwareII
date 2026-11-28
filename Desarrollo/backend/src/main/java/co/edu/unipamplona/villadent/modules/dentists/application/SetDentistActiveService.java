package co.edu.unipamplona.villadent.modules.dentists.application;

import co.edu.unipamplona.villadent.modules.dentists.domain.model.Dentist;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.DentistResult;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.SetDentistActiveUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.ClinicZonePort;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.DentistRepository;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.FutureAppointmentQuery;
import co.edu.unipamplona.villadent.shared.error.ConflictException;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.transaction.annotation.Transactional;

public class SetDentistActiveService implements SetDentistActiveUseCase {

    private final DentistRepository dentists;
    private final FutureAppointmentQuery futureAppointments;
    private final Clock clock;
    private final ClinicZonePort zones;

    public SetDentistActiveService(
            DentistRepository dentists,
            FutureAppointmentQuery futureAppointments,
            Clock clock,
            ClinicZonePort zones) {
        this.dentists = dentists;
        this.futureAppointments = futureAppointments;
        this.clock = clock;
        this.zones = zones;
    }

    @Override
    @Transactional
    public DentistResult setActive(Long id, boolean active) {
        Dentist dentist = dentists.findById(id)
                .orElseThrow(() -> new NotFoundException("No se encontró el odontólogo."));
        if (!active) {
            LocalDate today = LocalDate.ofInstant(clock.instant(), zones.zone());
            long future = futureAppointments.countActiveFrom(id, today);
            if (future > 0) {
                throw new ConflictException(
                        "DENTIST_HAS_FUTURE_APPOINTMENTS",
                        "El odontólogo tiene citas futuras activas (" + future
                                + "). Reprograma o cancela antes de desactivarlo.");
            }
        }
        return RegisterDentistService.toResult(dentists.save(dentist.changeActive(active)));
    }
}
