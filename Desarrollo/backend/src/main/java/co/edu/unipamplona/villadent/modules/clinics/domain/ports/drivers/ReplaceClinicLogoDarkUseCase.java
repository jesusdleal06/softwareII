package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface ReplaceClinicLogoDarkUseCase {

    /** Stores the dark-theme logo of the clinic and answers its public URL. */
    String replace(Long clinicId, byte[] bytes);

    /** Removes the dark-theme logo, leaving its column empty. */
    void clear(Long clinicId);
}
