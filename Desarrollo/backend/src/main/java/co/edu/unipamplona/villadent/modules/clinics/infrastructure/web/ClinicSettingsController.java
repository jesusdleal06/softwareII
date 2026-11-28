package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicSettingsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdateClinicSettingsUseCase;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The auxiliary edits the public profile of its own clinic (spec 6.0, 6.3). */
@RestController
@RequestMapping("/api/v1/clinic/settings")
public class ClinicSettingsController {

    private final GetClinicSettingsUseCase getSettings;
    private final UpdateClinicSettingsUseCase updateSettings;
    private final ClinicWebMapper mapper;

    public ClinicSettingsController(
            GetClinicSettingsUseCase getSettings,
            UpdateClinicSettingsUseCase updateSettings,
            ClinicWebMapper mapper) {
        this.getSettings = getSettings;
        this.updateSettings = updateSettings;
        this.mapper = mapper;
    }

    @GetMapping
    public ClinicSettingsResponse get() {
        return mapper.toSettingsResponse(getSettings.get(TenantContext.requireClinicId()));
    }

    @PutMapping
    public ClinicSettingsResponse update(@Valid @RequestBody UpdateClinicSettingsRequest request) {
        return mapper.toSettingsResponse(updateSettings.update(
                TenantContext.requireClinicId(), mapper.toCommand(request)));
    }
}
