package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers;

public interface ReceiveInboundMessageUseCase {

    /**
     * Applies an inbound WhatsApp text from a national phone number: a matching code verifies the
     * verification started for that phone; a wrong code counts one attempt.
     */
    void receive(InboundMessageCommand command);

    record InboundMessageCommand(String phone, String text) {
    }
}
