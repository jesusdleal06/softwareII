package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

/** Stores the clinic favicon and answers the URL the browser can load. */
public interface ClinicFaviconStorage {

    String store(byte[] bytes, String contentType);
}
