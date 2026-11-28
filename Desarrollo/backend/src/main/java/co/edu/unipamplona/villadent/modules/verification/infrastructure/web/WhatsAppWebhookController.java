package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase.InboundMessageCommand;
import co.edu.unipamplona.villadent.shared.whatsapp.InternationalPhoneFormatter;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Meta's WhatsApp Cloud API webhook: the patient sends the verification code to the clinic number
 * and the backend matches it here.
 */
@RestController
@RequestMapping(WhatsAppWebhookController.PATH)
public class WhatsAppWebhookController {

    public static final String PATH = "/api/v1/public/whatsapp/webhook";

    private static final int MAX_BODY_BYTES = 64 * 1024;

    private final ReceiveInboundMessageUseCase inbound;
    private final WhatsAppSignatureVerifier signatures;
    private final ObjectMapper objectMapper;
    private final String verifyToken;

    public WhatsAppWebhookController(
            ReceiveInboundMessageUseCase inbound,
            WhatsAppSignatureVerifier signatures,
            ObjectMapper objectMapper,
            @Value("${app.whatsapp.webhook-verify-token:}") String verifyToken) {
        this.inbound = inbound;
        this.signatures = signatures;
        this.objectMapper = objectMapper;
        this.verifyToken = verifyToken;
    }

    @GetMapping
    public ResponseEntity<String> handshake(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if (!"subscribe".equals(mode)
                || verifyToken == null || verifyToken.isBlank()
                || token == null
                || !constantTimeEquals(verifyToken, token)) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .body(challenge == null ? "" : challenge);
    }

    @PostMapping
    public ResponseEntity<Void> receive(
            @RequestBody(required = false) byte[] rawBody,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature) {
        if (rawBody != null && rawBody.length > MAX_BODY_BYTES) {
            return ResponseEntity.status(413).build();
        }
        if (!signatures.isValid(rawBody, signature)) {
            return ResponseEntity.status(401).build();
        }
        process(rawBody);
        return ResponseEntity.ok().build();
    }

    private void process(byte[] rawBody) {
        JsonNode root;
        try {
            root = objectMapper.readTree(new ByteArrayInputStream(rawBody));
        } catch (RuntimeException malformed) {
            // Meta only needs a quick 200; a malformed payload never changes the response.
            return;
        }
        for (JsonNode entry : root.path("entry")) {
            for (JsonNode change : entry.path("changes")) {
                for (JsonNode message : change.path("value").path("messages")) {
                    dispatch(message);
                }
            }
        }
    }

    private void dispatch(JsonNode message) {
        if (!"text".equals(message.path("type").asString())) {
            return;
        }
        String from = message.path("from").asString(null);
        String body = message.path("text").path("body").asString(null);
        if (from == null || body == null) {
            return;
        }
        String nationalPhone = InternationalPhoneFormatter.toNational(from);
        if (nationalPhone == null) {
            return;
        }
        inbound.receive(new InboundMessageCommand(nationalPhone, body));
    }

    private static boolean constantTimeEquals(String expected, String provided) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }
}
