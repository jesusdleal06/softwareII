package co.edu.unipamplona.villadent.modules.users.domain.model;

import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidPasswordException;

/**
 * The one rule a new staff password must satisfy. It is stated once here and used by the
 * reset and the change flows; the account creation predates it and keeps its own
 * contract, so this rule is never applied retroactively to an existing password.
 */
public final class PasswordPolicy {

    public static final int MINIMUM_LENGTH = 8;

    private PasswordPolicy() {
    }

    public static void require(String password) {
        if (password == null || password.isBlank() || password.length() < MINIMUM_LENGTH) {
            throw new InvalidPasswordException();
        }
    }
}
