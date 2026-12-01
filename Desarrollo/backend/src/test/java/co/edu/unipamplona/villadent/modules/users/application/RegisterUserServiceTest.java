package co.edu.unipamplona.villadent.modules.users.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyExistsException;
import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationPolicy;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.RegisterUserUseCase.RegisterUserCommand;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendEmailVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.ClinicMailbox;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RegisterUserServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T15:00:00Z");

    @Mock
    private UserRepository users;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private ClinicMailbox clinicMailbox;

    @Mock
    private SendEmailVerificationUseCase verificationLink;

    private RegisterUserService service;

    @BeforeEach
    void setUp() {
        service = new RegisterUserService(
                users,
                passwordHasher,
                new EmailVerificationPolicy(clinicMailbox, Clock.fixed(NOW, ZoneOffset.UTC)),
                verificationLink);
    }

    private void savingReturnsTheSameUser() {
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            return new User(7L, user.name(), user.email(), user.passwordHash(), user.role(), true,
                    user.clinicId() == null ? 1L : user.clinicId(), user.emailVerifiedAt());
        });
    }

    @Test
    void storesTheHashAndNormalizesTheEmail() {
        when(clinicMailbox.hasActiveMailbox()).thenReturn(false);
        when(users.existsByClinicAndEmail("ana@villadent.co")).thenReturn(false);
        when(passwordHasher.hash("secret")).thenReturn("hash");
        savingReturnsTheSameUser();

        var summary = service.register(new RegisterUserCommand(
                "Ana María", "  ANA@Villadent.CO ", "secret", Role.AUXILIAR));

        assertThat(summary.id()).isEqualTo(7L);
        assertThat(summary.email()).isEqualTo("ana@villadent.co");
        assertThat(summary.role()).isEqualTo(Role.AUXILIAR);
        verify(passwordHasher).hash("secret");
    }

    @Test
    @DisplayName("With an active mailbox the account is stored pending and gets the link")
    void createsAPendingAccountAndSendsTheLink() {
        when(clinicMailbox.hasActiveMailbox()).thenReturn(true);
        when(users.existsByClinicAndEmail("ana@villadent.co")).thenReturn(false);
        when(passwordHasher.hash("secret")).thenReturn("hash");
        savingReturnsTheSameUser();

        service.register(new RegisterUserCommand("Ana María", "ana@villadent.co", "secret", Role.AUXILIAR));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().isEmailVerified()).isFalse();
        assertThat(saved.getValue().emailVerifiedAt()).isNull();

        ArgumentCaptor<User> notified = ArgumentCaptor.forClass(User.class);
        verify(verificationLink).sendTo(notified.capture());
        assertThat(notified.getValue().id()).isEqualTo(7L);
        assertThat(notified.getValue().isEmailVerified()).isFalse();
    }

    @Test
    @DisplayName("Without an active mailbox the account is born verified and nothing is sent")
    void createsAVerifiedAccountWithoutSendingAnything() {
        when(clinicMailbox.hasActiveMailbox()).thenReturn(false);
        when(users.existsByClinicAndEmail("ana@villadent.co")).thenReturn(false);
        when(passwordHasher.hash("secret")).thenReturn("hash");
        savingReturnsTheSameUser();

        service.register(new RegisterUserCommand("Ana María", "ana@villadent.co", "secret", Role.AUXILIAR));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().isEmailVerified()).isTrue();
        assertThat(saved.getValue().emailVerifiedAt()).isEqualTo(NOW);
        verify(verificationLink, never()).sendTo(any());
    }

    @Test
    void rejectsADuplicateEmailWithoutHashing() {
        when(users.existsByClinicAndEmail("ana@villadent.co")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterUserCommand(
                "Ana", "ana@villadent.co", "secret", Role.AUXILIAR)))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(passwordHasher, never()).hash(any());
        verify(verificationLink, never()).sendTo(any());
    }
}
