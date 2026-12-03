package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.MarkWhatsAppReconnectionRequiredUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;
import java.time.Clock;

public final class MarkWhatsAppReconnectionRequiredService
        implements MarkWhatsAppReconnectionRequiredUseCase {

    private static final String REASON = "meta_auth_error";

    private final WhatsAppSignupRepository repository;
    private final Clock clock;

    public MarkWhatsAppReconnectionRequiredService(WhatsAppSignupRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public void markRequiresReconnection(long clinicId) {
        repository.recordAccountState(clinicId, "requiere_reconexion", REASON, clock.instant(), null);
    }
}
