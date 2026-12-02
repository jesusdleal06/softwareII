package co.edu.unipamplona.villadent.shared.demo;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Resolves the clinics that receive demo data. The {@code app.demo.clinic-slugs}
 * property lists them by slug; when it is not set, only the {@code demo} clinic
 * is selected. A configured slug that does not exist or is inactive is skipped
 * with a warning, so a typo never stops the application.
 *
 * <p>The three demo seeders share this component instead of filtering the active
 * clinics on their own, so they always agree on which clinics are demo clinics.
 */
@Component
@Profile("demo")
public class DemoClinicSelector {

    private static final Logger LOG = LoggerFactory.getLogger(DemoClinicSelector.class);
    static final String DEFAULT_SLUG = "demo";

    private final ClinicRepository clinics;
    private final String clinicSlugs;

    public DemoClinicSelector(
            ClinicRepository clinics,
            @Value("${app.demo.clinic-slugs:demo}") String clinicSlugs) {
        this.clinics = clinics;
        this.clinicSlugs = clinicSlugs;
    }

    /**
     * Returns the active clinics listed as demo clinics, in the order the property
     * declares them. Unknown or inactive slugs are logged and left out.
     */
    public List<Clinic> select() {
        Map<String, Clinic> activeBySlug = new LinkedHashMap<>();
        for (Clinic clinic : clinics.findAllActive()) {
            activeBySlug.putIfAbsent(clinic.slug().value(), clinic);
        }
        List<Clinic> selected = new ArrayList<>();
        for (String slug : configuredSlugs()) {
            Clinic clinic = activeBySlug.get(slug);
            if (clinic == null) {
                LOG.warn("Demo clinic '{}' is not an active clinic; it will not be seeded", slug);
                continue;
            }
            selected.add(clinic);
        }
        return List.copyOf(selected);
    }

    private List<String> configuredSlugs() {
        if (clinicSlugs == null || clinicSlugs.isBlank()) {
            return List.of(DEFAULT_SLUG);
        }
        List<String> slugs = new ArrayList<>();
        for (String part : clinicSlugs.split(",")) {
            String slug = part.trim().toLowerCase(Locale.ROOT);
            if (!slug.isEmpty() && !slugs.contains(slug)) {
                slugs.add(slug);
            }
        }
        return slugs.isEmpty() ? List.of(DEFAULT_SLUG) : List.copyOf(slugs);
    }
}
