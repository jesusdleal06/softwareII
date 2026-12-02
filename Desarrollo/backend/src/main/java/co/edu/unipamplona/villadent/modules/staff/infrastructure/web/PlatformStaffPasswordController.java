package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPlatformStaffPasswordUseCase;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The password of a clinic's staff, from the platform panel.
 *
 * <p>The route follows {@link PlatformStaffMfaController} — a clinic in the path, then the
 * resource inside it — because the platform session belongs to no clinic and the tenant
 * has to come from the request. Only {@code PLATAFORMA} reaches
 * {@code /api/v1/platform/**} (see {@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/v1/platform/clinics/{clinicId}/staff")
public class PlatformStaffPasswordController {

    private final ResetPlatformStaffPasswordUseCase resetPassword;

    public PlatformStaffPasswordController(ResetPlatformStaffPasswordUseCase resetPassword) {
        this.resetPassword = resetPassword;
    }

    /**
     * Replaces the password of one account of that clinic with a temporary one, shown only
     * in this answer. The account must change it before anything else. A user that is not
     * in that clinic answers {@code 404}.
     */
    @PostMapping("/{userId}/password/reset")
    public PlatformPasswordResetResponse resetPassword(
            @PathVariable Long clinicId, @PathVariable Long userId) {
        return new PlatformPasswordResetResponse(resetPassword.reset(clinicId, userId));
    }
}
