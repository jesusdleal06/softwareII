package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens;

/** Base URL (ending in a slash) used to build the patient's manage link. */
public interface ManageLinkBaseProvider {

    String base();
}
