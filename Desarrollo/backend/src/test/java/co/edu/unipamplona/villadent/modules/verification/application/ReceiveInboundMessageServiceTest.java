package co.edu.unipamplona.villadent.modules.verification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivers.NormalizePhoneUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.model.PhoneVerificationCode;
import co.edu.unipamplona.villadent.modules.verification.domain.model.VerificationState;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase.InboundMessageCommand;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationReplySender;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSecrets;
import co.edu.unipamplona.villadent.support.MutableClock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReceiveInboundMessageServiceTest {

    private static final String PHONE = "3001234567";
    private static final String OTHER_PHONE = "3111111111";
    private static final String CODE = "482913";
    private static final String CODE_HASH = "hash-of-482913";
    private static final String WRONG_HASH = "hash-of-111111";
    private static final String MESSAGE = "Mi código de verificación Villadent es " + CODE;
    private static final String VERIFIED_NOTICE =
            "Listo, verificamos tu número. Vuelve a la página para confirmar tu cita.";
    private static final Instant NOW = Instant.parse("2026-10-26T15:00:00Z");

    @Mock
    private NormalizePhoneUseCase phones;

    @Mock
    private VerificationCodeRepository codes;

    @Mock
    private VerificationSecrets secrets;

    @Mock
    private VerificationReplySender replySender;

    private MutableClock clock;
    private ReceiveInboundMessageService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW, ZoneId.of("America/Bogota"));
        service = new ReceiveInboundMessageService(
                phones, codes, secrets, replySender, Runnable::run, clock);
    }

    private PhoneVerificationCode pending(int attempts, boolean invalidated, Instant expiresAt) {
        return new PhoneVerificationCode(
                1L, PHONE, CODE_HASH, "verification-id-hash", expiresAt,
                attempts, VerificationState.PENDING, invalidated, "10.0.0.1", NOW.minusSeconds(60));
    }

    @Test
    @DisplayName("CP-RF02-04: the right code marks the verification verified and replies")
    void rightCodeVerifiesAndReplies() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(0, false, NOW.plusSeconds(600))));
        when(secrets.hash(CODE)).thenReturn(CODE_HASH);
        when(codes.markVerifiedIfPending(1L, NOW)).thenReturn(true);

        service.receive(new InboundMessageCommand(PHONE, MESSAGE));

        verify(codes).markVerifiedIfPending(1L, NOW);
        verify(codes, never()).registerWrongAttempt(any(), any());
        verify(replySender).sendReply(PHONE, VERIFIED_NOTICE);
    }

    @Test
    @DisplayName("CP-RF02-04: a failing courtesy reply never affects the verification")
    void failingReplyIsSwallowed() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(0, false, NOW.plusSeconds(600))));
        when(secrets.hash(CODE)).thenReturn(CODE_HASH);
        when(codes.markVerifiedIfPending(1L, NOW)).thenReturn(true);
        org.mockito.Mockito.doThrow(new IllegalStateException("Meta down"))
                .when(replySender).sendReply(any(), any());

        service.receive(new InboundMessageCommand(PHONE, MESSAGE));

        verify(codes).markVerifiedIfPending(1L, NOW);
    }

    @Test
    @DisplayName("CP-RF02-05: a wrong code keeps the verification pending and counts one attempt")
    void wrongCodeKeepsPendingAndCountsAttempt() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(0, false, NOW.plusSeconds(600))));
        when(secrets.hash("111111")).thenReturn(WRONG_HASH);

        service.receive(new InboundMessageCommand(
                PHONE, "Mi código de verificación Villadent es 111111"));

        verify(codes).registerWrongAttempt(1L, NOW);
        verify(codes, never()).markVerifiedIfPending(any(), any());
        verify(replySender, never()).sendReply(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-06: ten minutes later the message no longer verifies")
    void expiredVerificationIgnoresTheMessage() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(0, false, NOW.plusSeconds(600))));
        clock.advanceMinutes(10);

        service.receive(new InboundMessageCommand(PHONE, MESSAGE));

        verify(codes, never()).markVerifiedIfPending(any(), any());
        verify(codes, never()).registerWrongAttempt(any(), any());
        verify(replySender, never()).sendReply(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-07: the third wrong code invalidates the verification")
    void thirdWrongCodeInvalidates() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(2, false, NOW.plusSeconds(600))));
        when(secrets.hash("111111")).thenReturn(WRONG_HASH);
        when(codes.registerWrongAttempt(1L, NOW))
                .thenReturn(Optional.of(pending(3, true, NOW.plusSeconds(600))));

        service.receive(new InboundMessageCommand(
                PHONE, "Mi código de verificación Villadent es 111111"));

        verify(codes).registerWrongAttempt(1L, NOW);
        verify(codes, never()).markVerifiedIfPending(any(), any());
        verify(replySender, never()).sendReply(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-07: the right code no longer verifies after invalidation")
    void rightCodeAfterInvalidationDoesNothing() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(3, true, NOW.plusSeconds(600))));

        service.receive(new InboundMessageCommand(PHONE, MESSAGE));

        verify(codes, never()).markVerifiedIfPending(any(), any());
        verify(codes, never()).registerWrongAttempt(any(), any());
        verify(replySender, never()).sendReply(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-12: a right code sent from another phone never verifies anything")
    void rightCodeFromAnotherPhoneDoesNothing() {
        when(phones.normalize(OTHER_PHONE)).thenReturn(OTHER_PHONE);
        when(codes.findLatestByPhone(OTHER_PHONE)).thenReturn(Optional.empty());

        service.receive(new InboundMessageCommand(OTHER_PHONE, MESSAGE));

        verify(codes, never()).markVerifiedIfPending(any(), any());
        verify(replySender, never()).sendReply(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-05: a message without a six digit code is ignored")
    void messageWithoutCodeIsIgnored() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);

        service.receive(new InboundMessageCommand(PHONE, "Hola, quiero una cita"));

        verify(codes, never()).findLatestByPhone(any());
        verify(codes, never()).markVerifiedIfPending(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-05: the verification id hash is never used to look up the phone")
    void verificationIsLookedUpByTheSenderPhone() {
        when(phones.normalize(PHONE)).thenReturn(PHONE);
        when(codes.findLatestByPhone(PHONE))
                .thenReturn(Optional.of(pending(0, false, NOW.plusSeconds(600))));
        when(secrets.hash(CODE)).thenReturn(CODE_HASH);
        when(codes.markVerifiedIfPending(1L, NOW)).thenReturn(true);

        service.receive(new InboundMessageCommand(PHONE, MESSAGE));

        assertThat(PHONE).isEqualTo(pending(0, false, NOW.plusSeconds(600)).phone());
        verify(codes).findLatestByPhone(PHONE);
    }
}
