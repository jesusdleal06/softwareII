package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/** Public confirmation of a staff email address. */
public interface VerifyEmailUseCase {

    /**
     * Consumes the token of a confirmation link and marks the account as verified.
     *
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidEmailVerificationTokenException
     *     when the token expired, was already used or does not exist.
     */
    VerifiedEmail verify(String token);

    record VerifiedEmail(String email) {
    }
}
