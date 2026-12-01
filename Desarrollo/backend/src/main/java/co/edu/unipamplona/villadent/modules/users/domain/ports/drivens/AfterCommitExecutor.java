package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/**
 * Defers an action until the transaction of the current work commits, so nothing
 * external happens for data that was rolled back.
 */
public interface AfterCommitExecutor {

    void execute(Runnable action);
}
