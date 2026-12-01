package co.edu.unipamplona.villadent.shared.email;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The mail could not be delivered through the mailbox of the clinic. The message is
 * what a caller may show; the cause stays available for the log, and never carries the
 * application password.
 */
public class EmailDeliveryException extends DomainException {

    public EmailDeliveryException(String detail) {
        super("EMAIL_DELIVERY_FAILED", detail, 502);
    }

    public EmailDeliveryException(String detail, Throwable cause) {
        super("EMAIL_DELIVERY_FAILED", detail, 502, cause);
    }
}
