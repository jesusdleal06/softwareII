package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/** Public step that consumes the link and stores the new password. */
public interface ResetPasswordUseCase {

    /**
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidPasswordResetTokenException
     *     when the link expired, was already used or never existed
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidPasswordException
     *     when the new password does not satisfy the policy
     */
    void reset(String rawToken, String newPassword);
}
