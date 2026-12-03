package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.Instant;
import java.util.UUID;

/** A single-use Embedded Signup intent. Only the SHA-256 of the state is stored. */
public record WhatsAppSignupIntent(
        UUID id,
        long clinicId,
        long userId,
        byte[] stateHash,
        Instant createdAt,
        Instant expiresAt,
        Instant usedAt
) {
}
