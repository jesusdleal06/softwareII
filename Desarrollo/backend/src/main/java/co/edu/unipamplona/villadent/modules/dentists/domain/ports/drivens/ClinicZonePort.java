package co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens;

import java.time.ZoneId;

/** Zone of the clinic that owns the dentist being handled. */
public interface ClinicZonePort {

    ZoneId zone();
}
