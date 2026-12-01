package co.edu.unipamplona.villadent.modules.users.infrastructure.security;

import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidMfaChallengeException;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.MfaChallengeTokens;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * The challenge of the second step: a five minute JWT signed with the same key and the
 * same issuer as the session token, so there is one secret in the deployment and no
 * second cryptography to keep right.
 *
 * <p>It carries the account and its clinic and the claim that marks it as a challenge.
 * The resource server refuses that claim, so a challenge is worth nothing on its own:
 * only {@code POST /api/v1/auth/login/mfa} accepts it, and it dies there.
 */
@Component
public class JwtMfaChallengeAdapter implements MfaChallengeTokens {

    /** How long the second step may take. */
    public static final Duration LIFETIME = Duration.ofMinutes(5);

    /** Claim that tells a challenge from a session token. */
    public static final String PURPOSE_CLAIM = "mfa";
    public static final String PURPOSE = "challenge";

    private static final String ISSUER = "agendapro";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Clock clock;

    public JwtMfaChallengeAdapter(
            JwtEncoder encoder,
            @Qualifier("mfaChallengeJwtDecoder") JwtDecoder mfaChallengeJwtDecoder,
            Clock clock) {
        this.encoder = encoder;
        this.decoder = mfaChallengeJwtDecoder;
        this.clock = clock;
    }

    @Override
    public String issue(User user) {
        Instant issuedAt = Instant.now(clock);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.email())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(LIFETIME))
                .claim(PURPOSE_CLAIM, PURPOSE)
                .claim("userId", user.id());
        if (user.clinicId() != null) {
            claims.claim("clinicId", user.clinicId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    @Override
    public MfaChallengeIdentity read(String challenge) {
        if (challenge == null || challenge.isBlank()) {
            throw new InvalidMfaChallengeException();
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(challenge);
        } catch (RuntimeException invalid) {
            // Bad signature, expired or not a challenge at all: one answer for the three.
            throw new InvalidMfaChallengeException();
        }
        if (!(jwt.getClaim("userId") instanceof Number userId)) {
            throw new InvalidMfaChallengeException();
        }
        Long clinicId = jwt.getClaim("clinicId") instanceof Number clinic ? clinic.longValue() : null;
        return new MfaChallengeIdentity(userId.longValue(), clinicId);
    }
}
