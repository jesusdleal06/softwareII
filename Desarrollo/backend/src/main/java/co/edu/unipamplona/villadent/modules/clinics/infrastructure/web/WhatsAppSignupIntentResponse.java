package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import java.time.Instant;

/**
 * Data the browser needs to open the Meta Embedded Signup window. The app
 * secret is never part of this response.
 */
public record WhatsAppSignupIntentResponse(
        String intentId,
        String state,
        String appId,
        String configId,
        String graphVersion,
        Instant expiresAt
) {
}
