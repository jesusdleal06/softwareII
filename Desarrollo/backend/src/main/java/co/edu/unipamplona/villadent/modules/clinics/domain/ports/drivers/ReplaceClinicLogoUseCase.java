package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface ReplaceClinicLogoUseCase {

    /** Stores the logo of the clinic and answers its public URL. */
    String replace(Long clinicId, byte[] bytes);

    /** Removes the logo of the clinic, leaving its column empty. */
    void clear(Long clinicId);
}
