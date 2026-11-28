package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens;

/**
 * Runs a side effect only once the current transaction has committed.
 *
 * <p>A booking holds the clinic row lock until it commits, so anything that can
 * block (a WhatsApp call) must leave the transaction first. With no active
 * transaction the action runs immediately.
 */
public interface AfterCommitExecutor {

    void execute(Runnable action);
}
