package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.WhatsAppSignupException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupConfig;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppSignupIntent;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.StartWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRateLimiter;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

public class StartWhatsAppEmbeddedSignupService implements StartWhatsAppEmbeddedSignupUseCase {

    static final String UNAVAILABLE_CODE = "WHATSAPP_SIGNUP_UNAVAILABLE";
    static final String UNAVAILABLE_DETAIL = "La conexión automática con WhatsApp no está disponible.";
    static final String RATE_LIMITED_CODE = "WHATSAPP_SIGNUP_RATE_LIMITED";
    static final String RATE_LIMITED_DETAIL = "Demasiados intentos. Espera un momento e intenta de nuevo.";
    static final int INTENTS_PER_HOUR = 5;
    static final Duration INTENT_TTL = Duration.ofMinutes(10);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MetaSignupConfig config;
    private final WhatsAppSignupRepository repository;
    private final WhatsAppSignupRateLimiter intentRateLimiter;
    private final Clock clock;

    public StartWhatsAppEmbeddedSignupService(
            MetaSignupConfig config,
            WhatsAppSignupRepository repository,
            WhatsAppSignupRateLimiter intentRateLimiter,
            Clock clock) {
        this.config = config;
        this.repository = repository;
        this.intentRateLimiter = intentRateLimiter;
        this.clock = clock;
    }

    @Override
    public Result start(long clinicId, long userId) {
        if (!config.configured()) {
            throw new WhatsAppSignupException(UNAVAILABLE_CODE, UNAVAILABLE_DETAIL, 503);
        }
        if (!intentRateLimiter.allowIntent(clinicId, userId)) {
            throw new WhatsAppSignupException(RATE_LIMITED_CODE, RATE_LIMITED_DETAIL, 429);
        }

        Instant now = clock.instant();
        String state = newState();
        byte[] stateHash = sha256(state);
        UUID intentId = UUID.randomUUID();
        Instant expiresAt = now.plus(INTENT_TTL);
        repository.createIntent(new WhatsAppSignupIntent(
                intentId, clinicId, userId, stateHash, now, expiresAt, null));

        return new Result(intentId.toString(), state, config.appId(), config.configId(),
                config.graphVersion(), expiresAt);
    }

    private static String newState() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no disponible.", exception);
        }
    }
}
