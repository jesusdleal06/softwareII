package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

/** Stores the clinic logo and answers the URL the browser can load. */
public interface ClinicLogoStorage {

    String store(byte[] bytes, String contentType);
}
