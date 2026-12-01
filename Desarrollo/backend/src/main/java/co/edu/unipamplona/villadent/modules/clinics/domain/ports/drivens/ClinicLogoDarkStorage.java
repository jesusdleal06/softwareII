package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

/** Stores the clinic dark-theme logo and answers the URL the browser can load. */
public interface ClinicLogoDarkStorage {

    String store(byte[] bytes, String contentType);
}
