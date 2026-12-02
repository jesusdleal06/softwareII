package co.edu.unipamplona.villadent.modules.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The link of a password reset lives one hour, counted from the injected clock, and the
 * boundary belongs to the past: a token issued at T stops working at T + 1 hour.
 */
class PasswordResetTokenTest {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    @Test
    @DisplayName("CP-RF15-04: rechaza un enlace vencido")
    void rejectsAnExpiredLink() {
        PasswordResetToken token = PasswordResetToken.issue("a".repeat(64), 7L, NOW);

        assertThat(PasswordResetToken.VALIDITY).isEqualTo(Duration.ofHours(1));
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(1)));
        assertThat(token.isExpired(NOW.plus(Duration.ofHours(1)).minusSeconds(1))).isFalse();
        assertThat(token.isExpired(NOW.plus(Duration.ofHours(1)))).isTrue();
        assertThat(token.isExpired(NOW.plus(Duration.ofHours(1)).plusSeconds(1))).isTrue();
    }
}
