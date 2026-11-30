package co.edu.unipamplona.villadent.modules.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmailVerificationTokenTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-11-30T10:00:00Z");

    @Test
    @DisplayName("The confirmation link of a new account lives 24 hours")
    void livesTwentyFourHours() {
        EmailVerificationToken token = EmailVerificationToken.issue("a".repeat(64), 7L, null, ISSUED_AT);

        assertThat(EmailVerificationToken.VALIDITY).isEqualTo(Duration.ofHours(24));
        assertThat(token.createdAt()).isEqualTo(ISSUED_AT);
        assertThat(token.expiresAt()).isEqualTo(ISSUED_AT.plus(Duration.ofHours(24)));
        assertThat(token.isUsed()).isFalse();
        assertThat(token.createdBy()).isNull();
    }

    @Test
    @DisplayName("A link is valid until its last second and expired from the 24 hour mark")
    void expiresAtTheBoundary() {
        EmailVerificationToken token = EmailVerificationToken.issue("a".repeat(64), 7L, null, ISSUED_AT);

        assertThat(token.isExpired(ISSUED_AT)).isFalse();
        assertThat(token.isExpired(ISSUED_AT.plus(Duration.ofHours(24)).minusSeconds(1))).isFalse();
        assertThat(token.isExpired(ISSUED_AT.plus(Duration.ofHours(24)))).isTrue();
        assertThat(token.isExpired(ISSUED_AT.plus(Duration.ofDays(2)))).isTrue();
    }

    @Test
    @DisplayName("A token is only created with the hash of the secret and an owner account")
    void requiresTheHashAndTheAccount() {
        assertThatThrownBy(() -> EmailVerificationToken.issue(" ", 7L, null, ISSUED_AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hash");
        assertThatThrownBy(() -> EmailVerificationToken.issue("a".repeat(64), null, null, ISSUED_AT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> EmailVerificationToken.issue("a".repeat(64), 7L, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("The resend records the staff member that asked for it")
    void keepsTheAuthorOfTheResend() {
        EmailVerificationToken token = EmailVerificationToken.issue("a".repeat(64), 7L, 3L, ISSUED_AT);

        assertThat(token.createdBy()).isEqualTo(3L);
        assertThat(token.userId()).isEqualTo(7L);
        assertThat(token.tokenHash()).isEqualTo("a".repeat(64));
        assertThat(token.isExpired(ISSUED_AT.plus(Duration.ofHours(2)))).isFalse();
    }
}
