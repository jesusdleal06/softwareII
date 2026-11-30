package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface ReplaceClinicLogoUseCase {

    /** Stores the logo of the clinic and answers its public URL. */
    String replace(Long clinicId, byte[] bytes);
}
