package co.edu.unipamplona.villadent.modules.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.ClinicMailbox;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * The anti-lockout rule: the only place that decides whether a new account must confirm
 * its address. With a mailbox the account is born pending; without one it is born
 * verified, because there would be no way for its owner to become verified.
 */
@ExtendWith(MockitoExtension.class)
class EmailVerificationPolicyTest {

    private static final Instant NOW = Instant.parse("2026-11-30T15:00:00Z");

    @Mock
    private ClinicMailbox clinicMailbox;

    private EmailVerificationPolicy policy() {
        return new EmailVerificationPolicy(clinicMailbox, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("A clinic with an active mailbox creates the account pending")
    void pendingWhenTheClinicHasAMailbox() {
        when(clinicMailbox.hasActiveMailbox()).thenReturn(true);

        assertThat(policy().emailVerifiedAtForNewAccount()).isEmpty();
    }

    @Test
    @DisplayName("A clinic without an active mailbox creates the account already verified")
    void verifiedWhenTheClinicHasNoMailbox() {
        when(clinicMailbox.hasActiveMailbox()).thenReturn(false);

        assertThat(policy().emailVerifiedAtForNewAccount()).contains(NOW);
    }
}
