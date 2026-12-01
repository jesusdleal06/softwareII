package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import java.util.List;

/**
 * What the staff screen needs to finish configuring the second factor: the secret to
 * print, the URL the QR code is drawn from and the ten recovery codes.
 *
 * <p>The codes are shown <b>once</b>: only their hash is stored, so this answer is the
 * only chance to copy them.
 */
public record EnrollMfaResponse(String secret, String otpauthUrl, List<String> recoveryCodes) {
}
