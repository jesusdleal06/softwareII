package co.edu.unipamplona.villadent.modules.verification.infrastructure.transaction;

import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.AfterCommitScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class TransactionalAfterCommitScheduler implements AfterCommitScheduler {

    @Override
    public void afterCommit(Runnable action) {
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
