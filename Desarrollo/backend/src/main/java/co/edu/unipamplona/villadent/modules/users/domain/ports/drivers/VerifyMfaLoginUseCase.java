package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.LoginUseCase.LoginResult;

/**
 * Second step of the login: the challenge issued after the password is exchanged for
 * the code of the authenticator app or a recovery code, and only then for the session
 * token.
 */
public interface VerifyMfaLoginUseCase {

    /**
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidMfaChallengeException
     *     when the challenge expired, was altered or is not a challenge
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidMfaCodeException
     *     when the code does not match, is a replay or the factor is no longer active
     */
    LoginResult verify(String challenge, String code);
}
