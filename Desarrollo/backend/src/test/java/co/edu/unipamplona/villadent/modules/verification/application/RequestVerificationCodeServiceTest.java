package co.edu.unipamplona.villadent.modules.verification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivers.NormalizePhoneUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.error.TooManyCodeRequestsException;
import co.edu.unipamplona.villadent.modules.verification.domain.error.VerificationUnavailableException;
import co.edu.unipamplona.villadent.modules.verification.domain.model.PhoneVerificationCode;
import co.edu.unipamplona.villadent.modules.verification.domain.model.VerificationState;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase.RequestCodeCommand;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase.VerificationChallenge;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSecrets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RequestVerificationCodeServiceTest {

    private static final String PHONE = "3001234567";
    private static final String CLIENT_IP = "10.0.0.7";
    private static final String CODE = "123456";
    private static final String VERIFICATION_ID = "verification-id";
    private static final String CODE_HASH = "hash-of-123456";
    private static final String VERIFICATION_ID_HASH = "hash-of-verification-id";
    private static final String BUSINESS_NUMBER = "573160992256";
    private static final Instant NOW = Instant.parse("2026-10-26T15:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneId.of("America/Bogota"));
    private static final Instant ONE_HOUR_AGO = NOW.minus(1, ChronoUnit.HOURS);

    @Mock
    private NormalizePhoneUseCase phones;

    @Mock
    private VerificationCodeRepository codes;

    @Mock
    private VerificationSecrets secrets;

    private RequestVerificationCodeService service;

    @BeforeEach
    void setUp() {
        service = new RequestVerificationCodeService(phones, codes, secrets, CLOCK, BUSINESS_NUMBER, 3, 10);
        when(phones.normalize(PHONE)).thenReturn(PHONE);
    }

    @Test
    @DisplayName("CP-RF02-04: stores only the hashes and returns the code and verification id")
    void storesOnlyTheHashesAndReturnsTheChallenge() {
        when(secrets.newCode()).thenReturn(CODE);
        when(secrets.newVerificationId()).thenReturn(VERIFICATION_ID);
        when(secrets.hash(CODE)).thenReturn(CODE_HASH);
        when(secrets.hash(VERIFICATION_ID)).thenReturn(VERIFICATION_ID_HASH);

        VerificationChallenge challenge = service.request(new RequestCodeCommand(PHONE, CLIENT_IP));

        assertThat(challenge.verificationId()).isEqualTo(VERIFICATION_ID);
        assertThat(challenge.code()).isEqualTo(CODE);
        assertThat(challenge.expiresAt()).isEqualTo(NOW.plus(10, ChronoUnit.MINUTES));

        ArgumentCaptor<PhoneVerificationCode> saved = ArgumentCaptor.forClass(PhoneVerificationCode.class);
        verify(codes).save(saved.capture());
        PhoneVerificationCode stored = saved.getValue();
        assertThat(stored.phone()).isEqualTo(PHONE);
        assertThat(stored.codeHash()).isEqualTo(CODE_HASH);
        assertThat(stored.codeHash()).isNotEqualTo(CODE);
        assertThat(stored.verificationIdHash()).isEqualTo(VERIFICATION_ID_HASH);
        assertThat(stored.verificationIdHash()).isNotEqualTo(VERIFICATION_ID);
        assertThat(stored.expiresAt()).isEqualTo(NOW.plus(10, ChronoUnit.MINUTES));
        assertThat(stored.attempts()).isZero();
        assertThat(stored.state()).isEqualTo(VerificationState.PENDING);
        assertThat(stored.clientIp()).isEqualTo(CLIENT_IP);
        verify(codes).invalidateActiveByPhone(PHONE);
    }

    @Test
    @DisplayName("CP-RF02-08: counters are read under their transaction locks")
    void countersAreReadUnderTheirTransactionLocks() {
        when(secrets.newCode()).thenReturn(CODE);
        when(secrets.newVerificationId()).thenReturn(VERIFICATION_ID);
        when(codes.countByPhoneSince(PHONE, ONE_HOUR_AGO)).thenReturn(1L);
        when(codes.countByClientIpSince(CLIENT_IP, ONE_HOUR_AGO)).thenReturn(2L);

        service.request(new RequestCodeCommand(PHONE, CLIENT_IP));

        InOrder order = inOrder(codes);
        order.verify(codes).lockPhoneRequests(PHONE);
        order.verify(codes).lockClientIpRequests(CLIENT_IP);
        order.verify(codes).countByPhoneSince(PHONE, ONE_HOUR_AGO);
        order.verify(codes).countByClientIpSince(CLIENT_IP, ONE_HOUR_AGO);
        order.verify(codes).invalidateActiveByPhone(PHONE);
        order.verify(codes).save(any(PhoneVerificationCode.class));
    }

    @Test
    @DisplayName("CP-RF02-08: requests without a client ip skip the ip limit")
    void requestsWithoutAClientIpSkipTheIpLimit() {
        when(secrets.newCode()).thenReturn(CODE);
        when(secrets.newVerificationId()).thenReturn(VERIFICATION_ID);

        service.request(new RequestCodeCommand(PHONE, " "));

        verify(codes, never()).lockClientIpRequests(any());
        verify(codes, never()).countByClientIpSince(any(), any());
    }

    @Test
    @DisplayName("CP-RF02-08: a fourth code for the same phone in one hour is rejected")
    void fourthRequestForTheSamePhoneIsRejected() {
        when(codes.countByPhoneSince(PHONE, ONE_HOUR_AGO)).thenReturn(3L);

        assertThatThrownBy(() -> service.request(new RequestCodeCommand(PHONE, CLIENT_IP)))
                .isInstanceOf(TooManyCodeRequestsException.class)
                .hasMessage(TooManyCodeRequestsException.MESSAGE);
        verify(codes, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-08: an eleventh code from the same client ip in one hour is rejected")
    void eleventhRequestFromTheSameIpIsRejected() {
        when(codes.countByPhoneSince(PHONE, ONE_HOUR_AGO)).thenReturn(1L);
        when(codes.countByClientIpSince(CLIENT_IP, ONE_HOUR_AGO)).thenReturn(10L);

        assertThatThrownBy(() -> service.request(new RequestCodeCommand(PHONE, CLIENT_IP)))
                .isInstanceOf(TooManyCodeRequestsException.class)
                .hasMessage(TooManyCodeRequestsException.MESSAGE);
        verify(codes, never()).save(any());
    }

    @Test
    @DisplayName("CP-RF02-04: a missing clinic number makes the verification unavailable and stores nothing")
    void missingBusinessNumberStoresNothing() {
        RequestVerificationCodeService withoutNumber =
                new RequestVerificationCodeService(phones, codes, secrets, CLOCK, " ", 3, 10);

        assertThatThrownBy(() -> withoutNumber.request(new RequestCodeCommand(PHONE, CLIENT_IP)))
                .isInstanceOf(VerificationUnavailableException.class)
                .hasMessage(VerificationUnavailableException.MESSAGE);
        verifyNoInteractions(codes, secrets);
    }
}
