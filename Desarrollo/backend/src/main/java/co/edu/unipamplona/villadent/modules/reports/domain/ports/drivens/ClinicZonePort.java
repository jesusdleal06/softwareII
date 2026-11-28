package co.edu.unipamplona.villadent.modules.reports.domain.ports.drivens;

import java.time.ZoneId;

/** Zone of the clinic that owns the report being exported. */
public interface ClinicZonePort {

    ZoneId zone();

    /**
     * Legacy Villadent zone for callers that run without a selected clinic,
     * such as tooling and unit tests. Production wires the clinic-aware adapter.
     */
    static ClinicZonePort legacyDefault() {
        return () -> ZoneId.of("America/Bogota");
    }
}
