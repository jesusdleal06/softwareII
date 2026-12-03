package co.edu.unipamplona.villadent.modules.clinics.domain.model;

/**
 * Signals a failure while talking to Meta during the embedded signup flow.
 * The {@code pinInvalid} flag lets the application map a phone registration
 * failure to the user-facing PIN message without leaking Meta details.
 */
public class MetaSignupException extends RuntimeException {

    private final boolean pinInvalid;

    public MetaSignupException(String message, boolean pinInvalid) {
        super(message);
        this.pinInvalid = pinInvalid;
    }

    public MetaSignupException(String message, boolean pinInvalid, Throwable cause) {
        super(message, cause);
        this.pinInvalid = pinInvalid;
    }

    public boolean pinInvalid() {
        return pinInvalid;
    }
}
