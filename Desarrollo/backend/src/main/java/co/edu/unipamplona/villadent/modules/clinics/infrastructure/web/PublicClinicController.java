package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/clinic")
public class PublicClinicController {

    private final GetPublicClinicProfileUseCase getPublicClinicProfile;
    private final ClinicWebMapper mapper;

    public PublicClinicController(
            GetPublicClinicProfileUseCase getPublicClinicProfile,
            ClinicWebMapper mapper) {
        this.getPublicClinicProfile = getPublicClinicProfile;
        this.mapper = mapper;
    }

    @GetMapping
    public PublicClinicResponse getPublicClinic() {
        return mapper.toResponse(getPublicClinicProfile.getById(TenantContext.requireClinicId()));
    }
}
