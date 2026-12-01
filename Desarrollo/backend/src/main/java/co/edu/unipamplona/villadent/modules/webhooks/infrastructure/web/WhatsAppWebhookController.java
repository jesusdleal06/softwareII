package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import co.edu.unipamplona.villadent.modules.webhooks.application.WebhookHandling;
import co.edu.unipamplona.villadent.modules.webhooks.application.WhatsAppWebhookService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The WhatsApp webhook of the platform (spec 5.6, S11).
 *
 * <ul>
 *   <li>{@code GET} is the subscription handshake of Meta: it echoes
 *       {@code hub.challenge} only when {@code hub.mode} is {@code subscribe} and
 *       {@code hub.verify_token} matches {@code app.whatsapp.webhook-verify-token}.</li>
 *   <li>{@code POST} carries the events. The signature is checked over the raw
 *       body with the platform app secret, the clinic is resolved by
 *       {@code metadata.phone_number_id} and the answer is 200 without any write,
 *       including when no clinic owns that number (CP-RF14-11).</li>
 * </ul>
 *
 * <p>The route lives under {@code /api/v1/public/**}, which is anonymous, because
 * Meta calls it without credentials.
 */
@RestController
public class WhatsAppWebhookController {

    public static final String PATH = "/api/v1/public/whatsapp/webhook";

    private static final int MAX_BODY_BYTES = 64 * 1024;
    public static final String SIGNATURE_HEADER = "X-Hub-Signature-256";

    private static final String SUBSCRIBE_MODE = "subscribe";
    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);

    private final WhatsAppWebhookService webhook;
    private final String verifyToken;

    public WhatsAppWebhookController(
            WhatsAppWebhookService webhook,
            @Value("${app.whatsapp.webhook-verify-token:}") String verifyToken) {
        this.webhook = webhook;
        this.verifyToken = verifyToken == null ? "" : verifyToken;
    }

    /** Meta's subscription handshake: answer with the challenge, or nothing. */
    @GetMapping(PATH)
    public ResponseEntity<String> verifySubscription(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if (!SUBSCRIBE_MODE.equals(mode)) {
            log.warn("Se rechazó el handshake del webhook de WhatsApp: hub.mode={}.", mode);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (verifyToken.isBlank()) {
            log.error("Se rechazó el handshake del webhook de WhatsApp: "
                    + "app.whatsapp.webhook-verify-token no está configurado.");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (token == null || !sameToken(verifyToken, token)) {
            log.warn("Se rechazó el handshake del webhook de WhatsApp: el token de verificación no coincide.");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (challenge == null || challenge.isBlank()) {
            log.warn("Se rechazó el handshake del webhook de WhatsApp: falta hub.challenge.");
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                .body(challenge);
    }

    /** An event. Always acknowledged with 200 unless the call cannot be trusted. */
    @PostMapping(PATH)
    public ResponseEntity<Void> receiveEvent(
            @RequestHeader(name = SIGNATURE_HEADER, required = false) String signature,
            HttpServletRequest request) throws IOException {
        // The raw bytes are what Meta signed: never a re-serialized payload.
        byte[] rawBody = request.getInputStream().readAllBytes();
        if (rawBody.length > MAX_BODY_BYTES) {
            log.warn("Se rechazó el evento del webhook de WhatsApp: el cuerpo supera los 64 KB.");
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).build();
        }
        WebhookHandling handling = webhook.receive(signature, rawBody);
        return switch (handling.result()) {
            case ACCEPTED -> {
                log.info("Webhook de WhatsApp de la clínica {} recibido; no se procesa ningún evento todavía.",
                        handling.clinicId());
                yield ResponseEntity.ok().build();
            }
            case UNKNOWN_CLINIC -> {
                // Meta must not retry an event nobody can own, so it is a 200.
                log.warn("Se ignoró un webhook de WhatsApp: el número {} no pertenece a ninguna clínica.",
                        handling.phoneNumberId());
                yield ResponseEntity.ok().build();
            }
            case REJECTED_SIGNATURE -> {
                log.warn("Se rechazó un webhook de WhatsApp con una firma inválida o ausente.");
                yield ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            case REJECTED_UNCONFIGURED -> {
                log.error("Se rechazó un webhook de WhatsApp: app.whatsapp.app-secret no está configurado.");
                yield ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
            }
        };
    }

    /** Constant time comparison, so the token cannot be guessed by timing. */
    private static boolean sameToken(String expected, String provided) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }
}
