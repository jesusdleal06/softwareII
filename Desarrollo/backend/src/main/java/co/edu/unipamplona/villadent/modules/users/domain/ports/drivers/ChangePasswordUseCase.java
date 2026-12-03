package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.IssuedToken;

/** Changing the own password with the session already open. */
public interface ChangePasswordUseCase {

    /**
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidCurrentPasswordException
     *     when the current password does not match
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidPasswordException
     *     when the new password does not satisfy the policy
     */
    IssuedToken change(Long clinicId, Long userId, String currentPassword, String newPassword);
}
