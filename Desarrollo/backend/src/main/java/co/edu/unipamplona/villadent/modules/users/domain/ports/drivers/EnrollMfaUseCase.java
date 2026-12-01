package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Configures the second factor of the signed-in account. It does not activate it: the
 * account must prove, with one code of its authenticator app, that the secret reached
 * the app before the factor starts being required.
 */
public interface EnrollMfaUseCase {

    Enrollment enroll(Long clinicId, Long userId);

    /**
     * @param secret         the base32 secret the app stores
     * @param otpauthUrl     the URL a QR code is drawn from
     * @param recoveryCodes  the ten single-use codes, shown only in this answer
     */
    record Enrollment(String secret, String otpauthUrl, java.util.List<String> recoveryCodes) {
    }
}
