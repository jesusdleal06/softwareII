package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/** Random token of a confirmation link and the hash the database keeps. */
public interface EmailVerificationSecrets {

    /** @return a 32 byte URL safe random token. */
    String newToken();

    /** @return the SHA-256 hex digest of the value. */
    String hash(String value);
}
