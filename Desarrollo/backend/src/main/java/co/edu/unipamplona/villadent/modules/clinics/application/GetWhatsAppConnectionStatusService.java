package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppConnectionStatus;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetWhatsAppConnectionStatusUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;

public class GetWhatsAppConnectionStatusService implements GetWhatsAppConnectionStatusUseCase {

    private final WhatsAppSignupRepository repository;

    public GetWhatsAppConnectionStatusService(WhatsAppSignupRepository repository) {
        this.repository = repository;
    }

    @Override
    public WhatsAppConnectionStatus status(long clinicId) {
        return repository.findConnection(clinicId)
                .map(WhatsAppConnectionStatus::from)
                .orElseGet(WhatsAppConnectionStatus::none);
    }
}
