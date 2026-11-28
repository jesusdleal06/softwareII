package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Minimal platform surface so the ROLE_PLATAFORMA route rule is testable.
 */
// TODO(A12): replace this stub with the real platform clinic management API.
@RestController
@RequestMapping("/api/v1/platform/clinics")
public class PlatformClinicController {

    @GetMapping
    public List<PlatformClinicResponse> list() {
        return List.of();
    }

    public record PlatformClinicResponse(Long id, String slug, String name, boolean active) {
    }
}
