package co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.UpdateOwnDentistProfileUseCase.ProfileUpdate;
import java.time.LocalTime;
import java.util.List;

public interface RegisterDentistUseCase {

    DentistResult register(RegisterDentistCommand command);

    /**
     * One window the creation asks for explicitly. An empty or null list means the
     * dentist inherits the clinic's opening hours instead.
     */
    record ScheduleSlot(int dayOfWeek, LocalTime start, LocalTime end) {
    }

    record RegisterDentistCommand(
            String name,
            String specialty,
            Long userId,
            ProfileUpdate initialProfile,
            List<ScheduleSlot> schedules) {

        public RegisterDentistCommand(String name, String specialty, Long userId) {
            this(name, specialty, userId, null, null);
        }

        public RegisterDentistCommand(String name, String specialty, Long userId, ProfileUpdate initialProfile) {
            this(name, specialty, userId, initialProfile, null);
        }
    }
}
