package co.edu.unipamplona.villadent.modules.appointments.infrastructure.web;

import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentOrigin;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.BookAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.ChangeAppointmentStatusUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetAgendaUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetAvailabilityUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetAvailabilityUseCase.AvailabilityQuery;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.RescheduleStaffAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.DentistResult;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.FindDentistByUserIdUseCase;
import co.edu.unipamplona.villadent.shared.error.ForbiddenException;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import co.edu.unipamplona.villadent.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private final BookAppointmentUseCase bookAppointmentUseCase;
    private final GetAgendaUseCase getAgendaUseCase;
    private final GetAvailabilityUseCase getAvailabilityUseCase;
    private final ChangeAppointmentStatusUseCase changeAppointmentStatusUseCase;
    private final RescheduleStaffAppointmentUseCase rescheduleStaffAppointmentUseCase;
    private final FindDentistByUserIdUseCase findDentistByUserIdUseCase;
    private final AppointmentWebMapper mapper;
    private final CurrentUser currentUser;

    public AppointmentController(
            BookAppointmentUseCase bookAppointmentUseCase,
            GetAgendaUseCase getAgendaUseCase,
            GetAvailabilityUseCase getAvailabilityUseCase,
            ChangeAppointmentStatusUseCase changeAppointmentStatusUseCase,
            RescheduleStaffAppointmentUseCase rescheduleStaffAppointmentUseCase,
            FindDentistByUserIdUseCase findDentistByUserIdUseCase,
            AppointmentWebMapper mapper,
            CurrentUser currentUser) {
        this.bookAppointmentUseCase = bookAppointmentUseCase;
        this.getAgendaUseCase = getAgendaUseCase;
        this.getAvailabilityUseCase = getAvailabilityUseCase;
        this.changeAppointmentStatusUseCase = changeAppointmentStatusUseCase;
        this.rescheduleStaffAppointmentUseCase = rescheduleStaffAppointmentUseCase;
        this.findDentistByUserIdUseCase = findDentistByUserIdUseCase;
        this.mapper = mapper;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<StaffAppointmentResponse> agenda(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long dentistId) {
        return getAgendaUseCase.agenda(date, ownDentistId(dentistId)).stream()
                .map(mapper::toStaffResponse)
                .toList();
    }

    /**
     * The same free slots the public site offers, for the staff screens: the manual booking
     * of the agenda and the reschedule of an existing appointment.
     *
     * <p>It is its own authenticated read on purpose. The public endpoint carries a brake on
     * automation counted per client IP, which both roles of a clinic share with its patients
     * behind the same address; reading the manual panel's hours from there spent that quota
     * and left the panel without hours, so staff reads are not counted against it.
     */
    @GetMapping("/availability")
    public AvailabilityResponse availability(
            @RequestParam Long dentistId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam Long procedureId) {
        return AvailabilityResponse.of(getAvailabilityUseCase.get(
                new AvailabilityQuery(ownDentistId(dentistId), date, procedureId)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffAppointmentResponse book(@Valid @RequestBody BookAppointmentRequest request) {
        return mapper.toStaffResponse(
                bookAppointmentUseCase.book(mapper.toCommand(request, AppointmentOrigin.MANUAL)));
    }

    @PatchMapping("/{id}/status")
    public StaffAppointmentResponse changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody ChangeAppointmentStatusRequest request) {
        return mapper.toStaffResponse(
                changeAppointmentStatusUseCase.changeStatus(id, request.status(), ownDentistId(null)));
    }

    @PatchMapping("/{id}/reschedule")
    public StaffAppointmentResponse reschedule(
            @PathVariable Long id,
            @Valid @RequestBody RescheduleAppointmentRequest request) {
        return mapper.toStaffResponse(rescheduleStaffAppointmentUseCase.reschedule(
                id, request.date(), request.time(), ownDentistId(null)));
    }

    private Long ownDentistId(Long requestedDentistId) {
        if (!currentUser.isDentist()) {
            return requestedDentistId;
        }
        Long userId = currentUser.userId();
        DentistResult own = findDentistByUserIdUseCase.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("No se encontró el odontólogo."));
        if (requestedDentistId != null && !requestedDentistId.equals(own.id())) {
            throw new ForbiddenException("No puedes consultar la agenda de otro odontólogo.");
        }
        return own.id();
    }
}
