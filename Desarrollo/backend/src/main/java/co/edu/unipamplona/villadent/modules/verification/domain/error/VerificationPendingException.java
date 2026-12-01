package co.edu.unipamplona.villadent.modules.verification.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class VerificationPendingException extends DomainException {

    public static final String MESSAGE = "Aún no recibimos tu mensaje de WhatsApp.";

    public VerificationPendingException() {
        super("VERIFICATION_PENDING", MESSAGE, 409);
    }
}
