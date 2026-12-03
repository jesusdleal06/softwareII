package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.RecordWhatsAppAccountEventUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;

import java.time.Clock;
import java.util.Optional;

public final class RecordWhatsAppAccountEventService implements RecordWhatsAppAccountEventUseCase {

    private final WhatsAppSignupRepository repository;
    private final Clock clock;

    public RecordWhatsAppAccountEventService(WhatsAppSignupRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public Optional<Long> record(String wabaId, String event) {
        Optional<Long> clinicId = repository.findClinicIdByWabaId(wabaId);
        if (clinicId.isEmpty()) {
            return Optional.empty();
        }
        String state = switch (event) {
            case "PARTNER_APP_UNINSTALLED", "ACCOUNT_DELETED", "PARTNER_REMOVED" -> "desconectado";
            case "ACCOUNT_RESTRICTION", "ACCOUNT_VIOLATION", "DISABLED_UPDATE" -> "restringido";
            default -> null;
        };
        if (state != null) {
            repository.recordAccountState(clinicId.get(), state, event, clock.instant(), null);
        }
        return clinicId;
    }
}
