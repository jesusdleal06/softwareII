package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/** Creates the temporary password that the platform administrator hands to a person. */
public interface TemporaryPasswordFactory {

    String generate();
}
