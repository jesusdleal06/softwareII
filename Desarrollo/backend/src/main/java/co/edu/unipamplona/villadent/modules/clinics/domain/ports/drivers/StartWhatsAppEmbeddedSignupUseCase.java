package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import java.time.Instant;

/** Starts an Embedded Signup intent for the clinic resolved from the session or the path. */
public interface StartWhatsAppEmbeddedSignupUseCase {

    Result start(long clinicId, long userId);

    record Result(String intentId, String state, String appId, String configId,
                  String graphVersion, Instant expiresAt) {
    }
}
