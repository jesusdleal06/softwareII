package co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens;

import java.time.ZoneId;

/** Zone of the clinic that owns the appointment being handled. */
public interface ClinicZonePort {

    ZoneId zone();
}
