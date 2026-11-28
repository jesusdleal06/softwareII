package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import co.edu.unipamplona.villadent.modules.clinics.infrastructure.security.UnconfiguredCredentialCipher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.credentials-key=",
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "app.whatsapp.token=legacy-token",
        "app.whatsapp.phone-number-id=123",
        "app.whatsapp.business-number=57300",
        "app.whatsapp.template-name=recordatorio"
})
class UnconfiguredCredentialsKeyStartupTest {

    @Autowired
    private CredentialCipher cipher;

    @Test
    void startsWithoutAKeyAndRefusesCredentialOperations() {
        assertThat(cipher).isInstanceOf(UnconfiguredCredentialCipher.class);
        assertThatThrownBy(() -> cipher.encrypt("token-privado"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_CREDENTIALS_KEY");
        assertThatThrownBy(() -> cipher.decrypt(new byte[] {1, 2, 3}))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_CREDENTIALS_KEY");
    }
}
