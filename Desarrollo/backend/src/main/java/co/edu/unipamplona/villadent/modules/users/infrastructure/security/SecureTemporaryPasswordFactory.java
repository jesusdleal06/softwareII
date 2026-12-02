package co.edu.unipamplona.villadent.modules.users.infrastructure.security;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.TemporaryPasswordFactory;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * A random temporary password: 12 bytes from {@link SecureRandom}, written in URL-safe
 * Base64 without padding (16 characters), safely over the eight-character rule.
 */
public class SecureTemporaryPasswordFactory implements TemporaryPasswordFactory {

    private static final int BYTES = 12;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String generate() {
        byte[] bytes = new byte[BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
