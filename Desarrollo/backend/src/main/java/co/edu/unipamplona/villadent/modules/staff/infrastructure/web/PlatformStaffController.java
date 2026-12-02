package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ListPlatformStaffUseCase;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/clinics/{clinicId}/staff")
public class PlatformStaffController {

    private final ListPlatformStaffUseCase staff;
    private final PlatformStaffWebMapper mapper;

    public PlatformStaffController(ListPlatformStaffUseCase staff, PlatformStaffWebMapper mapper) {
        this.staff = staff;
        this.mapper = mapper;
    }

    @GetMapping
    public List<PlatformStaffResponse> list(@PathVariable Long clinicId) {
        return staff.list(clinicId).stream().map(mapper::toResponse).toList();
    }
}
