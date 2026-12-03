package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyExistsException;
import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationPolicy;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendEmailVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.UpdateUserIdentityUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.UserSummary;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import org.springframework.transaction.annotation.Transactional;

public class UpdateUserIdentityService implements UpdateUserIdentityUseCase {

    private final UserRepository users;
    private final EmailVerificationPolicy verificationPolicy;
    private final SendEmailVerificationUseCase verificationLink;

    public UpdateUserIdentityService(
            UserRepository users,
            EmailVerificationPolicy verificationPolicy,
            SendEmailVerificationUseCase verificationLink) {
        this.users = users;
        this.verificationPolicy = verificationPolicy;
        this.verificationLink = verificationLink;
    }

    @Override
    @Transactional
    public UserSummary updateIdentity(Long id, UpdateUserIdentityCommand command) {
        User user = users.findById(id)
                .orElseThrow(() -> new NotFoundException("No se encontró el usuario."));
        String email = User.normalizeEmail(command.email());
        java.util.Optional<User> duplicate = user.clinicId() == null
                ? users.findByEmail(email)
                : users.findByClinicAndEmail(user.clinicId(), email);
        duplicate
                .filter(found -> !found.id().equals(id))
                .ifPresent(found -> {
                    throw new EmailAlreadyExistsException();
                });
        boolean emailChanged = !email.equals(user.email());
        User updated = user.changeIdentity(command.name(), email);
        if (!emailChanged || !verificationPolicy.requiresVerification()) {
            // Only the name changed, or no mailbox can deliver a link: the verification
            // stays as it was. The second case is the anti-lockout rule, so changing the
            // address of a clinic that cannot send mail never locks its owner out.
            return RegisterUserService.toSummary(users.save(updated));
        }
        // The new address is unproven, so the account goes back to pending and receives a
        // link. The token row is written in this transaction; the mail leaves after it.
        User pending = users.save(updated.markEmailPending());
        verificationLink.sendTo(pending);
        return RegisterUserService.toSummary(pending);
    }
}
