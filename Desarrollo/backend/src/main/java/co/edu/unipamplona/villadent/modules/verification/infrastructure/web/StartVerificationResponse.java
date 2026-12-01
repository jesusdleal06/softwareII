package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import java.time.Instant;

public record StartVerificationResponse(
        String verificationId,
        String code,
        String whatsappUrl,
        Instant expiresAt) {
}
