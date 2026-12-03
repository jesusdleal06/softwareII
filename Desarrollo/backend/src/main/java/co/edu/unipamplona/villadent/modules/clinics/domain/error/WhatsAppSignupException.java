package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** RFC 9457 error with a stable code for the Embedded Signup flow. */
public class WhatsAppSignupException extends DomainException {

    public WhatsAppSignupException(String errorCode, String detail, int status) {
        super(errorCode, detail, status);
    }

    public WhatsAppSignupException(String errorCode, String detail, int status, Throwable cause) {
        super(errorCode, detail, status, cause);
    }
}
