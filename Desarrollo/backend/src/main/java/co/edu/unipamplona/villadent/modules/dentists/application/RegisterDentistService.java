package co.edu.unipamplona.villadent.modules.dentists.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.model.Dentist;
import co.edu.unipamplona.villadent.modules.dentists.domain.model.Schedule;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.DentistResult;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.RegisterDentistUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.DentistRepository;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.ScheduleRepository;
import co.edu.unipamplona.villadent.shared.error.ConflictException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import org.springframework.transaction.annotation.Transactional;

public class RegisterDentistService implements RegisterDentistUseCase {

    private final DentistRepository dentists;
    private final ScheduleRepository schedules;
    private final GetClinicScheduleUseCase clinicSchedules;
    private final LongSupplier clinicId;

    public RegisterDentistService(
            DentistRepository dentists,
            ScheduleRepository schedules,
            GetClinicScheduleUseCase clinicSchedules,
            LongSupplier clinicId) {
        this.dentists = dentists;
        this.schedules = schedules;
        this.clinicSchedules = clinicSchedules;
        this.clinicId = clinicId;
    }

    @Override
    @Transactional
    public DentistResult register(RegisterDentistCommand command) {
        if (command.userId() != null && dentists.findByUserId(command.userId()).isPresent()) {
            throw new ConflictException(
                    "DENTIST_USER_ALREADY_LINKED",
                    "Ya existe un odontólogo vinculado a ese usuario.");
        }
        Dentist dentist = Dentist.create(command.name(), command.specialty(), command.userId());
        var profile = command.initialProfile();
        if (profile != null) {
            dentist = dentist.updateProfile(profile.firstName(), profile.secondName(), profile.firstSurname(),
                    profile.secondSurname(), profile.academicTitles(), profile.description());
        }
        Dentist saved = dentists.save(dentist);
        assignSchedules(saved, command.schedules());
        return toResult(saved);
    }

    /**
     * A new dentist must not start without availability: when the creation carries no
     * explicit schedule, it inherits the clinic's opening hours day by day and shift by
     * shift, so a new clinic is bookable without configuring each dentist. An explicit
     * schedule is never overwritten, and a dentist that already has rows is left untouched.
     */
    private void assignSchedules(Dentist dentist, List<ScheduleSlot> explicitSchedules) {
        List<ScheduleSlot> requested = explicitSchedules == null ? List.of() : explicitSchedules;
        if (requested.isEmpty() && !schedules.findByDentistId(dentist.id()).isEmpty()) {
            return;
        }
        ClinicSchedule clinicSchedule = clinicSchedules.getSchedule(clinicId.getAsLong());
        List<ScheduleSlot> windows = requested.isEmpty() ? inherit(clinicSchedule) : requested;
        for (ScheduleSlot window : windows) {
            schedules.save(Schedule.create(
                    dentist.id(), window.dayOfWeek(), window.start(), window.end(), clinicSchedule));
        }
    }

    private static List<ScheduleSlot> inherit(ClinicSchedule clinicSchedule) {
        List<ScheduleSlot> windows = new ArrayList<>();
        for (ClinicDaySchedule day : clinicSchedule.days()) {
            for (ClinicShift shift : day.shifts()) {
                windows.add(new ScheduleSlot(day.dayOfWeek(), shift.start(), shift.end()));
            }
        }
        return windows;
    }

    static DentistResult toResult(Dentist dentist) {
        return new DentistResult(
                dentist.id(),
                dentist.name(),
                dentist.specialty(),
                dentist.userId(),
                dentist.isActive(),
                dentist.profile());
    }
}
