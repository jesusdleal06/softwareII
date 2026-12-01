package co.edu.unipamplona.villadent.modules.clinics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ProvisionClinicUseCase.ProvisionClinicCommand;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.PlatformClinicRepository;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * S5: the first auxiliary of a new clinic is exempt from the email verification rule.
 * The clinic is created before any mailbox exists, so the account is born verified with
 * the moment set explicitly by its factory.
 */
@ExtendWith(MockitoExtension.class)
class ProvisionClinicServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T15:00:00Z");

    @Mock
    private PlatformClinicRepository clinics;

    @Mock
    private PasswordHasher passwordHasher;

    private ProvisionClinicService service() {
        return new ProvisionClinicService(
                clinics, passwordHasher, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("The first auxiliary of a new clinic is born verified")
    void theFirstAssistantIsBornVerified() {
        when(clinics.existsBySlug("nueva-clinica")).thenReturn(false);
        when(passwordHasher.hash("una-clave-larga")).thenReturn("hash");
        when(clinics.provision(any())).thenAnswer(invocation -> {
            PlatformClinicRepository.NewClinic requested = invocation.getArgument(0);
            return new Clinic(9L, new ClinicSlug(requested.slug()), requested.name(),
                    requested.shortName(), null, null, null, requested.timeZone(),
                    requested.countryCode(), true);
        });

        service().provision(new ProvisionClinicCommand(
                "nueva-clinica", "Nueva Clínica", "Nueva", "NC",
                "Auxiliar Nueva", "auxiliar@nueva.test", "una-clave-larga", 1L));

        ArgumentCaptor<PlatformClinicRepository.NewClinic> created =
                ArgumentCaptor.forClass(PlatformClinicRepository.NewClinic.class);
        verify(clinics).provision(created.capture());
        User assistant = created.getValue().firstAssistant();
        assertThat(assistant.role()).isEqualTo(Role.AUXILIAR);
        assertThat(assistant.isEmailVerified()).isTrue();
        assertThat(assistant.emailVerifiedAt()).isEqualTo(NOW);
        assertThat(assistant.email()).isEqualTo("auxiliar@nueva.test");
    }
}
