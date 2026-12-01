package co.edu.unipamplona.villadent.shared.e2e;

import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase.InboundMessageCommand;
import co.edu.unipamplona.villadent.shared.whatsapp.InternationalPhoneFormatter;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * E2E-only shortcut that feeds the inbound WhatsApp handler without Meta's signature, so the
 * browser flow can be exercised without a real WhatsApp account.
 */
@RestController
@Profile("e2e")
public class E2eWhatsAppInboundController {

    public static final String PATH = "/api/v1/e2e/whatsapp/inbound";

    private final ReceiveInboundMessageUseCase inbound;

    public E2eWhatsAppInboundController(ReceiveInboundMessageUseCase inbound) {
        this.inbound = inbound;
    }

    @PostMapping(PATH)
    public ResponseEntity<Void> receive(@RequestBody E2eWhatsAppInboundRequest request) {
        String nationalPhone = InternationalPhoneFormatter.toNational(request.phone());
        inbound.receive(new InboundMessageCommand(
                nationalPhone == null ? request.phone() : nationalPhone,
                request.text()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }
}
