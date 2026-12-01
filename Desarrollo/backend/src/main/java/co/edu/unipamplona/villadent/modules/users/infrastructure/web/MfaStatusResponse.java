package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

/** The state of the second factor after activating it. */
public record MfaStatusResponse(boolean active) {

    public static MfaStatusResponse activated() {
        return new MfaStatusResponse(true);
    }
}
