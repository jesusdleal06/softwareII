package co.edu.unipamplona.villadent.modules.users.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.modules.users.infrastructure.security.SecureEmailVerificationSecrets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * CP-RF15-11: at most three reset mails leave for one account in an hour; the extra
 * requests answer the same 202 and issue nothing.
 */
@ExtendWith(MockitoExtension.class)
class RequestPasswordResetServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");
    private static final long CLINIC_ID = 1L;
    private static final User ACTIVE = new User(
            7L, "Ana", "ana@villadent.co", "hash", Role.AUXILIAR, true, CLINIC_ID, NOW);

    @Mock
    private UserRepository users;

    @Mock
    private PasswordResetTokenRepository tokens;

    @Mock
    private PasswordResetSender sender;

    private final EmailVerificationSecrets secrets = new SecureEmailVerificationSecrets();
    private final List<Runnable> deferred = new ArrayList<>();
    private RequestPasswordResetService service;

    @BeforeEach
    void setUp() {
        AfterCommitExecutor recording = deferred::add;
        service = new RequestPasswordResetService(
                users, tokens, secrets, sender, recording, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void runDeferredActions() {
        List<Runnable> pending = List.copyOf(deferred);
        deferred.clear();
        pending.forEach(Runnable::run);
    }

    @Test
    @DisplayName("CP-RF15-11: limita los correos de restablecimiento")
    void sendsAtMostThreeMailsPerHour() {
        when(users.findByClinicAndEmail(CLINIC_ID, ACTIVE.email())).thenReturn(Optional.of(ACTIVE));
        when(tokens.countCreatedSince(eq(CLINIC_ID), eq(7L), any()))
                .thenReturn(0L, 1L, 2L, 3L);

        service.request(CLINIC_ID, ACTIVE.email());
        service.request(CLINIC_ID, ACTIVE.email());
        service.request(CLINIC_ID, ACTIVE.email());
        service.request(CLINIC_ID, ACTIVE.email());

        verify(tokens, times(3)).save(any());
        runDeferredActions();
        verify(sender, times(3)).sendResetLink(eq(ACTIVE), any());
    }
}
