package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase.InboundMessageCommand;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.InboundWhatsAppMessage;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.InboundMessageHandler;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.shared.whatsapp.InternationalPhoneFormatter;
import org.springframework.stereotype.Component;

/**
 * Feeds the patient-sent WhatsApp codes to the verification module. The webhook
 * resolved the clinic, so this adapter sets that tenant around the use case: the
 * verification tables are tenant filtered.
 */
@Component
public class VerificationInboundMessageHandler implements InboundMessageHandler {

    private final ReceiveInboundMessageUseCase inbound;

    public VerificationInboundMessageHandler(ReceiveInboundMessageUseCase inbound) {
        this.inbound = inbound;
    }

    @Override
    public void handle(Long clinicId, InboundWhatsAppMessage message) {
        String nationalPhone = InternationalPhoneFormatter.toNational(message.from());
        if (nationalPhone == null) {
            return;
        }
        TenantContext.runWith(
                clinicId,
                () -> inbound.receive(new InboundMessageCommand(nationalPhone, message.text())));
    }
}
