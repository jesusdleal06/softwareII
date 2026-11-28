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

    record LoginResult(String token, long expiresInSeconds, User user) {
    }
}
