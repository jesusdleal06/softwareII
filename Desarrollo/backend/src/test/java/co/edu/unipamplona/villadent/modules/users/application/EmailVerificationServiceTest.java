package co.edu.unipamplona.villadent.modules.users.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyVerifiedException;
import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidEmailVerificationTokenException;
import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.modules.users.infrastructure.security.SecureEmailVerificationSecrets;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * S5: the token of a confirmation link is stored as its SHA-256 hash, lives 24 hours and
 * is consumed once; the mail leaves only after the account transaction commits.
 */
@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final User PENDING =
            new User(7L, "Ana", "ana@villadent.co", "hash", Role.AUXILIAR, true, 1L, null);
    private static final User VERIFIED =
            new User(7L, "Ana", "ana@villadent.co", "hash", Role.AUXILIAR, true, 1L, NOW);

    @Mock
    private UserRepository users;

    @Mock
    private EmailVerificationTokenRepository tokens;

    @Mock
    private EmailVerificationSender sender;

    private final EmailVerificationSecrets secrets = new SecureEmailVerificationSecrets();
    private final List<Runnable> deferred = new ArrayList<>();
    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        AfterCommitExecutor recording = deferred::add;
        service = new EmailVerificationService(
                users, tokens, secrets, sender, recording, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void runDeferredActions() {
        List<Runnable> pending = List.copyOf(deferred);
        deferred.clear();
        pending.forEach(Runnable::run);
    }

    @Test
    @DisplayName("Only the SHA-256 of the token is stored, with 24 hours of validity")
    void storesTheHashAndNotTheToken() {
        service.sendTo(PENDING);

        ArgumentCaptor<EmailVerificationToken> stored = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokens).save(stored.capture());
        EmailVerificationToken token = stored.getValue();
        assertThat(token.tokenHash()).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(token.userId()).isEqualTo(7L);
        assertThat(token.createdBy()).isNull();
        assertThat(token.createdAt()).isEqualTo(NOW);
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));

        runDeferredActions();
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(sender).sendVerificationLink(eq(PENDING), raw.capture());
        assertThat(raw.getValue()).isNotEqualTo(token.tokenHash());
        assertThat(secrets.hash(raw.getValue())).isEqualTo(token.tokenHash());
    }

    @Test
    @DisplayName("The link leaves only after the account transaction commits")
    void sendsNothingBeforeTheCommit() {
        service.sendTo(PENDING);

        verify(sender, never()).sendVerificationLink(any(), anyString());
        assertThat(deferred).hasSize(1);

        runDeferredActions();

        verify(sender).sendVerificationLink(any(), anyString());
    }

    @Test
    @DisplayName("Resending to an already verified account is a conflict and sends nothing")
    void resendOfAVerifiedAccountIsAConflict() {
        when(users.findById(7L)).thenReturn(Optional.of(VERIFIED));

        var error = catchThrowableOfType(
                EmailAlreadyVerifiedException.class, () -> service.resend(7L, 3L));

        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(409);
        assertThat(error).hasMessage("El correo de este usuario ya está verificado.");
        verify(tokens, never()).save(any());
        verify(sender, never()).sendVerificationLink(any(), anyString());
    }

    @Test
    @DisplayName("An account of another clinic is not found, so no link leaves")
    void resendOfAnAccountOfAnotherClinicIsNotFound() {
        when(users.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resend(9L, 3L)).isInstanceOf(NotFoundException.class);
        verify(tokens, never()).save(any());
    }

    @Test
    @DisplayName("Resending to a pending account issues a new link with the author recorded")
    void resendOfAPendingAccountIssuesANewLink() {
        when(users.findById(7L)).thenReturn(Optional.of(PENDING));

        var result = service.resend(7L, 3L);

        assertThat(result.email()).isEqualTo("ana@villadent.co");
        ArgumentCaptor<EmailVerificationToken> stored = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokens).save(stored.capture());
        assertThat(stored.getValue().createdBy()).isEqualTo(3L);
        assertThat(stored.getValue().expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));

        runDeferredActions();
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(sender).sendVerificationLink(eq(PENDING), raw.capture());
        assertThat(secrets.hash(raw.getValue())).isEqualTo(stored.getValue().tokenHash());
    }

    @Test
    @DisplayName("A valid token verifies the account with the moment of the clock")
    void aValidTokenVerifiesTheAccount() {
        String rawToken = "raw-token-de-prueba";
        when(tokens.consume(secrets.hash(rawToken), NOW))
                .thenReturn(Optional.of(new EmailVerificationToken.Reference(7L, 1L)));
        when(users.findByIdInClinic(1L, 7L)).thenReturn(Optional.of(PENDING));

        var result = service.verify(rawToken);

        assertThat(result.email()).isEqualTo("ana@villadent.co");
        verify(users).saveInClinic(
                eq(1L), argThat(user -> user.isEmailVerified() && NOW.equals(user.emailVerifiedAt())));
    }

    @Test
    @DisplayName("An expired or already used token answers 400 and verifies nothing")
    void anExpiredOrUsedTokenIsABadRequest() {
        when(tokens.consume(anyString(), eq(NOW))).thenReturn(Optional.empty());

        var error = catchThrowableOfType(
                InvalidEmailVerificationTokenException.class, () -> service.verify("raw-token"));

        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(400);
        assertThat(error.getErrorCode()).isEqualTo("INVALID_EMAIL_VERIFICATION_TOKEN");
        assertThat(error).hasMessage("El enlace de verificación venció o ya se usó. Solicita uno nuevo.");
        verify(users, never()).saveInClinic(any(), any());
    }

    @Test
    @DisplayName("A blank token answers 400 without touching the store")
    void aBlankTokenIsABadRequest() {
        assertThatThrownBy(() -> service.verify("   "))
                .isInstanceOf(InvalidEmailVerificationTokenException.class);

        verifyNoInteractions(tokens);
        verify(users, never()).saveInClinic(any(), any());
    }
}
