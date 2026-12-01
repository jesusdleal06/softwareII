package co.edu.unipamplona.villadent.modules.verification.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class VerificationUnavailableException extends DomainException {

    public static final String MESSAGE =
            "La verificación por WhatsApp no está disponible en este momento.";

    public VerificationUnavailableException() {
        super("VERIFICATION_UNAVAILABLE", MESSAGE, 503);
    }
}
