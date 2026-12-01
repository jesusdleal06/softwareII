package co.edu.unipamplona.villadent.modules.users.infrastructure.transaction;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Registers the action as a transaction synchronization: it runs after commit and is
 * dropped when the transaction rolls back. The confirmation mail of a new account leaves
 * this way, so a refused send leaves the account pending instead of erasing it.
 */
public class TransactionAfterCommitExecutor implements AfterCommitExecutor {

    @Override
    public void execute(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
