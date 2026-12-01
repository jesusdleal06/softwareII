package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * S5: the token of the first auxiliary of a new clinic is written under the tenant of that
 * clinic, because the platform panel that asked for it has no clinic in the context.
 */
class FirstAssistantVerificationIssuerTest {

    private static final long NEW_CLINIC_ID = 9L;
    private static final String EMAIL = "auxiliar@nueva.test";

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    /** Records what the email verification use case would have issued. */
    private static final class RecordingUseCase
            implements co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendEmailVerificationUseCase {

        private final List<Long> clinicsWithLink = new java.util.ArrayList<>();

        @Override
        public void sendTo(User user) {
            clinicsWithLink.add(TenantContext.currentClinicId().orElse(null));
        }
    }

    @Test
    @DisplayName("The link of the first auxiliary is issued with the new clinic selected")
    void issuesTheLinkUnderTheTenantOfTheNewClinic() {
        RecordingUseCase verification = new RecordingUseCase();
        User pending = User.createPending("Auxiliar Nueva", EMAIL, "hash", Role.AUXILIAR, NEW_CLINIC_ID);
        FirstAssistantVerificationIssuer issuer =
                new FirstAssistantVerificationIssuer(userRepository(pending), verification);

        issuer.sendToFirstAssistant(NEW_CLINIC_ID, EMAIL);

        assertThat(verification.clinicsWithLink).containsExactly(NEW_CLINIC_ID);
        assertThat(TenantContext.currentClinicId())
                .as("the context of the platform panel is restored afterwards")
                .isEmpty();
    }

    @Test
    @DisplayName("An account that is not in the new clinic is a loud failure, not a silent skip")
    void failsWhenTheAssistantIsNotInTheNewClinic() {
        FirstAssistantVerificationIssuer issuer =
                new FirstAssistantVerificationIssuer(userRepository(null), new RecordingUseCase());

        assertThatThrownBy(() -> issuer.sendToFirstAssistant(NEW_CLINIC_ID, EMAIL))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(String.valueOf(NEW_CLINIC_ID));
        assertThat(TenantContext.currentClinicId()).isEmpty();
    }

    private static UserRepository userRepository(User found) {
        return new UserRepository() {
            @Override
            public Optional<User> findByEmail(String email) {
                return Optional.empty();
            }

            @Override
            public Optional<User> findByClinicAndEmail(Long clinicId, String email) {
                return found != null && NEW_CLINIC_ID == clinicId && EMAIL.equals(email)
                        ? Optional.of(found)
                        : Optional.empty();
            }

            @Override
            public boolean existsByClinicAndEmail(String email) {
                return false;
            }

            @Override
            public Optional<User> findById(Long id) {
                return Optional.empty();
            }

            @Override
            public Optional<User> findByClinicAndId(Long clinicId, Long id) {
                return Optional.empty();
            }

            @Override
            public List<User> findAll() {
                return List.of();
            }

            @Override
            public boolean existsActiveByRole(Role role) {
                return false;
            }

            @Override
            public User save(User user) {
                return user;
            }
        };
    }
}
