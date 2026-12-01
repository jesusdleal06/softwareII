package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens;

/**
 * Runs a side effect only after the current database transaction commits, so an observer never
 * sees (nor acts on) a verification that could still roll back.
 */
@FunctionalInterface
public interface AfterCommitScheduler {

    void afterCommit(Runnable action);
}
