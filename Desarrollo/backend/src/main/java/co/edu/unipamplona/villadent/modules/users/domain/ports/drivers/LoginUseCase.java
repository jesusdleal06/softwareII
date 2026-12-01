package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;

public interface LoginUseCase {

    LoginResult login(LoginCommand command);

    /**
     * @param clinicId          clinic resolved for the request host or slug; null on the platform host
     * @param fallbackClinicId  default clinic resolved on a Host that is neither a clinic nor the
     *                          platform host (local development); it lets the platform admin sign
     *                          in there after the clinic lookup misses
     */
    record LoginCommand(String email, String password, Long clinicId, Long fallbackClinicId) {
        public LoginCommand(String email, String password) {
            this(email, password, null, null);
        }

        public LoginCommand(String email, String password, Long clinicId) {
            this(email, password, clinicId, null);
        }
    }

    /**
     * Either a session token or a challenge, never both.
     *
     * @param token            the session token; null when the login stopped at the second step
     * @param expiresInSeconds lifetime of {@code token}; 0 when there is no token
     * @param user             the account that proved its password
     * @param challenge        the five minute challenge to exchange for a token; null when
     *                         the episode finished with the password
     */
    record LoginResult(String token, long expiresInSeconds, User user, String challenge) {

        public static LoginResult challenge(String challenge) {
            return new LoginResult(null, 0, null, challenge);
        }

        public boolean isChallenge() {
            return challenge != null;
        }
    }
}
