package co.edu.unipamplona.villadent.modules.verification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.verification.domain.error.CodeExpiredException;
import co.edu.unipamplona.villadent.modules.verification.domain.error.TooManyAttemptsException;
import co.edu.unipamplona.villadent.modules.verification.domain.error.VerificationPendingException;
import co.edu.unipamplona.villadent.modules.verification.domain.model.PhoneVerificationCode;
import co.edu.unipamplona.villadent.modules.verification.domain.model.VerificationState;
import co.edu.unipamplona.villadent.modules.verification.domain.model.VerificationToken;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.ActiveAppointmentLookup;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSecrets;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationTokenRepository;
import co.edu.unipamplona.villadent.support.MutableClock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExchangeVerificationTokenServiceTest {

    private static final String PHONE = "3001234567";
    private static final String VERIFICATION_ID = "verification-id";
    private static final String VERIFICATION_ID_HASH = "hash-of-verification-id";
    private static final String RAW_TOKEN = "raw-token";
    private static final String TOKEN_HASH = "hash-of-raw-token";
    private static final Instant NOW = Instant.parse("2026-10-26T15:00:00Z");

    @Mock
    private VerificationCodeRepository codes;

    @Mock
    private VerificationTokenRepository tokens;

    @Mock
    private VerificationSecrets secrets;

    @Mock
    private ActiveAppointmentLookup activeAppointments;

    private MutableClock clock;
    private ExchangeVerificationTokenService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW, ZoneId.of("America/Bogota"));
        service = new ExchangeVerificationTokenService(codes, tokens, secrets, activeAppointments, clock);
    }

    private PhoneVerificationCode verification(VerificationState state, boolean invalidated, Instant expiresAt) {
        return verification(0, state, invalidated, expiresAt);
    }

    private PhoneVerificationCode verification(
            int attempts, VerificationState state, boolean invalidated, Instant expiresAt) {
        return new PhoneVerificationCode(
                1L, PHONE, "code-hash", VERIFICATION_ID_HASH, expiresAt,
                attempts, state, invalidated, "10.0.0.1", NOW.minusSeconds(60));
    }

    @Test
    @DisplayName("CP-RF02-04: a verified phone exchanges the id for a single use token")
    void verifiedPhoneGetsAToken() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(VerificationState.VERIFIED, false,
                        NOW.plusSeconds(600))));
        when(codes.markConsumedIfVerified(VERIFICATION_ID_HASH, NOW)).thenReturn(true);
        when(secrets.newToken()).thenReturn(RAW_TOKEN);
        when(secrets.hash(RAW_TOKEN)).thenReturn(TOKEN_HASH);

        String token = service.exchange(VERIFICATION_ID).verificationToken();

        assertThat(token).isEqualTo(RAW_TOKEN);
        ArgumentCaptor<VerificationToken> saved = ArgumentCaptor.forClass(VerificationToken.class);
        verify(tokens).save(saved.capture());
        assertThat(saved.getValue().tokenHash()).isEqualTo(TOKEN_HASH);
        assertThat(saved.getValue().tokenHash()).isNotEqualTo(RAW_TOKEN);
        assertThat(saved.getValue().phone()).isEqualTo(PHONE);
        assertThat(saved.getValue().expiresAt()).isEqualTo(NOW.plus(15, ChronoUnit.MINUTES));
    }

    @Test
    @DisplayName("CP-RF02-05: a pending verification cannot be exchanged yet")
    void pendingVerificationIsRejected() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(VerificationState.PENDING, false,
                        NOW.plusSeconds(600))));

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(VerificationPendingException.class)
                .hasMessage(VerificationPendingException.MESSAGE);
        verify(tokens, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-06: an expired verification cannot be exchanged")
    void expiredVerificationIsRejected() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(VerificationState.PENDING, false,
                        NOW.plusSeconds(600))));
        clock.advanceMinutes(10);

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(CodeExpiredException.class)
                .hasMessage(CodeExpiredException.MESSAGE);
        verify(tokens, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-07: an invalidated verification reports too many attempts")
    void invalidatedVerificationIsRejected() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(PhoneVerificationCode.MAX_ATTEMPTS,
                        VerificationState.PENDING, true, NOW.plusSeconds(600))));

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(TooManyAttemptsException.class)
                .hasMessage(TooManyAttemptsException.MESSAGE);
        verify(tokens, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-06: a verification replaced by a newer one is rejected as expired")
    void supersededVerificationIsRejectedAsExpired() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(0, VerificationState.PENDING, true,
                        NOW.plusSeconds(600))));

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(CodeExpiredException.class)
                .hasMessage(CodeExpiredException.MESSAGE);
        verify(tokens, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-04: exchanging twice fails the second time")
    void secondExchangeIsRejected() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(VerificationState.CONSUMED, false,
                        NOW.plusSeconds(600))));

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(CodeExpiredException.class)
                .hasMessage(CodeExpiredException.MESSAGE);
        verify(tokens, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-06: an unknown verification id is rejected as expired")
    void unknownVerificationIdIsRejected() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(CodeExpiredException.class)
                .hasMessage(CodeExpiredException.MESSAGE);
    }

    private void verifiedExchangeReady() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(VerificationState.VERIFIED, false,
                        NOW.plusSeconds(600))));
        when(codes.markConsumedIfVerified(VERIFICATION_ID_HASH, NOW)).thenReturn(true);
        when(secrets.newToken()).thenReturn(RAW_TOKEN);
        when(secrets.hash(RAW_TOKEN)).thenReturn(TOKEN_HASH);
    }

    @Test
    @DisplayName("CP-RF07-06: the token tells a verified phone that it already has an active appointment")
    void verifiedPhoneWithAnActiveAppointmentIsFlagged() {
        verifiedExchangeReady();
        when(activeAppointments.hasActiveAppointment(PHONE)).thenReturn(true);

        var result = service.exchange(VERIFICATION_ID);

        assertThat(result.verificationToken()).isEqualTo(RAW_TOKEN);
        assertThat(result.activeAppointment()).isTrue();
    }

    @Test
    @DisplayName("CP-RF07-06: a verified phone without an active appointment is not flagged")
    void verifiedPhoneWithoutAnActiveAppointmentIsNotFlagged() {
        verifiedExchangeReady();
        when(activeAppointments.hasActiveAppointment(PHONE)).thenReturn(false);

        assertThat(service.exchange(VERIFICATION_ID).activeAppointment()).isFalse();
    }

    @Test
    @DisplayName("CP-RF07-06: an unverified phone never reveals whether it has an appointment")
    void pendingVerificationNeverLooksUpAppointments() {
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);
        when(codes.findByVerificationIdHash(VERIFICATION_ID_HASH))
                .thenReturn(Optional.of(verification(VerificationState.PENDING, false,
                        NOW.plusSeconds(600))));

        assertThatThrownBy(() -> service.exchange(VERIFICATION_ID))
                .isInstanceOf(VerificationPendingException.class);
        verify(activeAppointments, never()).hasActiveAppointment(any());
    }
}
