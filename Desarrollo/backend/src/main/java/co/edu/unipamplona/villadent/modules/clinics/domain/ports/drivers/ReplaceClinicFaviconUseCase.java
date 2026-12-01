package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface ReplaceClinicFaviconUseCase {

    /** Stores the favicon of the clinic and answers its public URL. */
    String replace(Long clinicId, byte[] bytes);

    /** Removes the favicon of the clinic, leaving its column empty. */
    void clear(Long clinicId);
}
