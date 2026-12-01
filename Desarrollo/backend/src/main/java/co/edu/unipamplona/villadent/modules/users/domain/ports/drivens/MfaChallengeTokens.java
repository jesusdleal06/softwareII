package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;

/**
 * The short signed token that carries the identity between the password step and the
 * code step of the login.
 *
 * <p>It is signed with the same key and issuer as the session token, but it is not a
 * session: it lives five minutes, it cannot reach any endpoint of the API and the
 * resource server refuses it as a credential. It only says "this account already
 * proved its password a moment ago".
 */
public interface MfaChallengeTokens {

    /** Issues the five minute challenge of one account. */
    String issue(User user);

    /**
     * Reads and verifies a challenge.
     *
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidMfaChallengeException
     *     when it expired, was altered or is not a challenge at all
     */
    MfaChallengeIdentity read(String challenge);

    /**
     * @param userId   the account that already passed the password step
     * @param clinicId its clinic, or null for a platform account
     */
    record MfaChallengeIdentity(Long userId, Long clinicId) {
    }
}
