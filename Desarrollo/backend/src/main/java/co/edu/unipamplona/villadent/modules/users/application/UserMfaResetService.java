package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPlatformUserMfaUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetUserMfaUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.MfaStore;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PlatformMfaReset;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reset of the second factor by somebody else: the auxiliary for a staff member of
 * their own clinic, the platform administrator for any clinic.
 *
 * <p>It is the way back in for a person that lost the phone and the recovery codes, so
 * it deliberately does not ask for a code. The account is looked up inside the clinic of
 * the caller (tenant scoped) or, for the platform, with the clinic as an argument and
 * through the platform pool.
 */
public class UserMfaResetService implements ResetUserMfaUseCase, ResetPlatformUserMfaUseCase {

    private static final String USER_NOT_FOUND = "No se encontró el usuario.";

    private final UserRepository users;
    private final MfaStore store;
    private final PlatformMfaReset platformReset;

    public UserMfaResetService(UserRepository users, MfaStore store, PlatformMfaReset platformReset) {
        this.users = users;
        this.store = store;
        this.platformReset = platformReset;
    }

    @Override
    @Transactional
    public void reset(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new NotFoundException(USER_NOT_FOUND));
        store.reset(user.clinicId(), user.id());
    }

    @Override
    @Transactional
    public void reset(Long clinicId, Long userId) {
        platformReset.resetInClinic(clinicId, userId);
    }
}
