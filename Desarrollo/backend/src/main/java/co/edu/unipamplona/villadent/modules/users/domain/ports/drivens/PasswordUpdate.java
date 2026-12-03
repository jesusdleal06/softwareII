package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import java.util.OptionalInt;

/** Writes the password and revokes its previous sessions as one database operation. */
public interface PasswordUpdate {

    /** Returns the new version, or empty if the account or expected version no longer matches. */
    OptionalInt replace(Long clinicId, Long userId, String passwordHash, Integer expectedVersion);
}
