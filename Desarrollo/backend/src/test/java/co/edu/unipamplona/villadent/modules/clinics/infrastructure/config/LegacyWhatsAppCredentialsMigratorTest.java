package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LegacyWhatsAppCredentialsMigratorTest {

    private static final byte[] ENCRYPTED = {9, 9, 9};
    private static final String PHONE_NUMBER_ID = "109900000000001";
    private static final String BUSINESS_NUMBER = "573001234567";

    private final ClinicRepository clinics = mock(ClinicRepository.class);
    private final GetClinicWhatsAppCredentialsUseCase credentials =
            mock(GetClinicWhatsAppCredentialsUseCase.class);
    private final CredentialCipher cipher = mock(CredentialCipher.class);

    @Test
    @DisplayName("Without environment values it logs and skips, never crashing")
    void skipsWhenTheEnvironmentIsEmpty() {
        LegacyWhatsAppCredentialsMigrator migrator = migrator("", "");

        migrator.migrate();

        verifyNoInteractions(clinics);
    }

    @Test
    @DisplayName("Clinic 1 is migrated only once")
    void skipsWhenTheClinicAlreadyHasCredentials() {
        when(clinics.findWhatsAppCredentials(LegacyWhatsAppCredentialsMigrator.LEGACY_CLINIC_ID))
                .thenReturn(Optional.of(stored()));
        LegacyWhatsAppCredentialsMigrator migrator = migrator("token-123", PHONE_NUMBER_ID);

        migrator.migrate();

        verify(clinics, never()).saveWhatsAppCredentials(any(), any());
    }

    @Test
    @DisplayName("Without a business number it skips instead of reusing the phone number id")
    void skipsWhenTheBusinessNumberIsMissing() {
        LegacyWhatsAppCredentialsMigrator migrator =
                migrator("token-123", PHONE_NUMBER_ID, "");

        migrator.migrate();

        verifyNoInteractions(clinics);
        verifyNoInteractions(cipher);
    }

    @Test
    @DisplayName("The legacy values are encrypted and stored for clinic 1")
    void encryptsAndStoresTheLegacyValues() {
        when(clinics.findWhatsAppCredentials(LegacyWhatsAppCredentialsMigrator.LEGACY_CLINIC_ID))
                .thenReturn(Optional.empty());
        when(cipher.encrypt("token-123")).thenReturn(ENCRYPTED);
        LegacyWhatsAppCredentialsMigrator migrator = migrator("token-123", PHONE_NUMBER_ID);

        migrator.migrate();

        ArgumentCaptor<WhatsAppCredentials> saved = ArgumentCaptor.forClass(WhatsAppCredentials.class);
        verify(clinics).saveWhatsAppCredentials(
                eq(LegacyWhatsAppCredentialsMigrator.LEGACY_CLINIC_ID), saved.capture());
        WhatsAppCredentials stored = saved.getValue();
        assertThat(stored.phoneNumberId()).isEqualTo(PHONE_NUMBER_ID);
        assertThat(stored.businessNumber()).isEqualTo(BUSINESS_NUMBER);
        assertThat(stored.encryptedToken()).isEqualTo(ENCRYPTED);
        assertThat(stored.reminderTemplate()).isEqualTo("recordatorio");
        assertThat(stored.verificationTemplate()).isNull();
        assertThat(stored.language()).isEqualTo("es");
        assertThat(stored.active()).isTrue();
        verify(credentials).invalidate(LegacyWhatsAppCredentialsMigrator.LEGACY_CLINIC_ID);
    }

    @Test
    @DisplayName("A storage failure is logged and never aborts startup")
    void aStorageFailureDoesNotAbortStartup() {
        when(clinics.findWhatsAppCredentials(LegacyWhatsAppCredentialsMigrator.LEGACY_CLINIC_ID))
                .thenReturn(Optional.empty());
        when(cipher.encrypt("token-123")).thenReturn(ENCRYPTED);
        doThrow(new IllegalStateException("duplicate key value violates unique constraint"))
                .when(clinics)
                .saveWhatsAppCredentials(
                        eq(LegacyWhatsAppCredentialsMigrator.LEGACY_CLINIC_ID), any());
        LegacyWhatsAppCredentialsMigrator migrator = migrator("token-123", PHONE_NUMBER_ID);

        assertThatCode(migrator::migrate).doesNotThrowAnyException();

        verify(credentials, never()).invalidate(any());
    }

    private LegacyWhatsAppCredentialsMigrator migrator(String token, String phoneNumberId) {
        return migrator(token, phoneNumberId, BUSINESS_NUMBER);
    }

    private LegacyWhatsAppCredentialsMigrator migrator(
            String token, String phoneNumberId, String businessNumber) {
        return new LegacyWhatsAppCredentialsMigrator(
                clinics, credentials, cipher, null,
                "credentials-key", token, phoneNumberId, businessNumber,
                "recordatorio", "");
    }

    private static WhatsAppCredentials stored() {
        return new WhatsAppCredentials(
                PHONE_NUMBER_ID, BUSINESS_NUMBER, ENCRYPTED,
                "recordatorio", null, "es", true);
    }
}
