package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import java.util.List;

/**
 * Recovery codes: handed out once, stored only as their hash and accepted in place of
 * the code of the authenticator app when the phone is lost or reset.
 */
public interface RecoveryCodeFactory {

    /** Ten new codes, in the order they are shown to the user. */
    List<String> newCodes();

    /** The hash that is stored for a code, forgiving dashes, spaces and case. */
    String hash(String code);
}
