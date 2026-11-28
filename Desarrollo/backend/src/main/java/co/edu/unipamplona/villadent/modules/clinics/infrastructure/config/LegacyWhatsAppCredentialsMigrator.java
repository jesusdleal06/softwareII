package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Copies the legacy {@code app.whatsapp.*} environment into the encrypted row of
 * clinic 1, exactly once. After that the environment is ignored. It never crashes
 * the application and never logs a secret: a missing key or value only skips it.
 */
@Component
public class LegacyWhatsAppCredentialsMigrator implements ApplicationRunner {

    /** Clinic 1 is Villadent, the only clinic that ever used the environment values. */
    static final long LEGACY_CLINIC_ID = 1L;
    private static final String DEFAULT_LANGUAGE = "es";

    private static final Logger log = LoggerFactory.getLogger(LegacyWhatsAppCredentialsMigrator.class);

    private final ClinicRepository clinics;
    private final GetClinicWhatsAppCredentialsUseCase credentials;
    private final CredentialCipher cipher;
    private final TransactionTemplate transactions;
    private final String credentialsKey;
    private final String token;
    private final String phoneNumberId;
    private final String businessNumber;
    private final String reminderTemplate;
    private final String verificationTemplate;

    public LegacyWhatsAppCredentialsMigrator(
            ClinicRepository clinics,
            GetClinicWhatsAppCredentialsUseCase credentials,
            CredentialCipher cipher,
            TransactionTemplate transactions,
            @Value("${app.credentials-key:}") String credentialsKey,
            @Value("${app.whatsapp.token:}") String token,
            @Value("${app.whatsapp.phone-number-id:}") String phoneNumberId,
            @Value("${app.whatsapp.business-number:}") String businessNumber,
            @Value("${app.whatsapp.template-name:}") String reminderTemplate,
            @Value("${app.whatsapp.verification-template-name:}") String verificationTemplate) {
        this.clinics = clinics;
        this.credentials = credentials;
        this.cipher = cipher;
        this.transactions = transactions;
        this.credentialsKey = credentialsKey.trim();
        this.token = token.trim();
        this.phoneNumberId = phoneNumberId.trim();
        this.businessNumber = businessNumber.trim();
        this.reminderTemplate = reminderTemplate.trim();
        this.verificationTemplate = verificationTemplate.trim();
    }

    @Override
    public void run(ApplicationArguments args) {
        // The try wraps the whole transaction: a value that only fails when the
        // transaction flushes at commit (for example a business number longer
        // than its column) must not crash startup either.
        try {
            TenantContext.runWith(LEGACY_CLINIC_ID,
                    () -> transactions.executeWithoutResult(status -> migrate()));
        } catch (RuntimeException exception) {
            log.warn("Legacy WhatsApp credentials migration failed ({}); startup continues",
                    exception.getClass().getSimpleName());
        }
    }

    /**
     * The migration itself, without the tenant and transaction wrapper, so a test can
     * call it directly.
     */
    public void migrate() {
        if (credentialsKey.isEmpty() || token.isEmpty() || phoneNumberId.isEmpty()
                || reminderTemplate.isEmpty()) {
            log.info("Legacy WhatsApp credentials skipped: the environment is not configured");
            return;
        }
        if (businessNumber.isEmpty()) {
            log.info("Legacy WhatsApp credentials skipped: APP_WHATSAPP_BUSINESS_NUMBER is required");
            return;
        }
        if (clinics.findWhatsAppCredentials(LEGACY_CLINIC_ID).isPresent()) {
            return;
        }
        try {
            clinics.saveWhatsAppCredentials(LEGACY_CLINIC_ID, new WhatsAppCredentials(
                    phoneNumberId,
                    businessNumber,
                    cipher.encrypt(token),
                    reminderTemplate,
                    verificationTemplate.isEmpty() ? null : verificationTemplate,
                    DEFAULT_LANGUAGE,
                    true));
            credentials.invalidate(LEGACY_CLINIC_ID);
            log.info("Legacy WhatsApp credentials migrated to clinic {}", LEGACY_CLINIC_ID);
        } catch (RuntimeException exception) {
            log.warn("Legacy WhatsApp credentials migration failed ({}); startup continues",
                    exception.getClass().getSimpleName());
        }
    }
}
