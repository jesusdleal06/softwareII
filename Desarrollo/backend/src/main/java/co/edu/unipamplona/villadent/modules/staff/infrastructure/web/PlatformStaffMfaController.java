package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPlatformUserMfaUseCase;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The second factor of a clinic's staff, from the platform panel.
 *
 * <p>The route follows the shape of {@code PlatformClinicController} — a clinic in the
 * path, then the resource inside it — because the platform session belongs to no clinic
 * and the tenant has to come from the request. Only {@code PLATAFORMA} reaches
 * {@code /api/v1/platform/**} (see {@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/v1/platform/clinics/{clinicId}/staff")
public class PlatformStaffMfaController {

    private final ResetPlatformUserMfaUseCase resetUserMfa;

    public PlatformStaffMfaController(ResetPlatformUserMfaUseCase resetUserMfa) {
        this.resetUserMfa = resetUserMfa;
    }

    /**
     * Removes the factor of one account of that clinic, so it signs in with its password
     * again. A user that is not in that clinic answers {@code 404}.
     */
    @PostMapping("/{userId}/mfa/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetMfa(@PathVariable Long clinicId, @PathVariable Long userId) {
        resetUserMfa.reset(clinicId, userId);
    }
}
