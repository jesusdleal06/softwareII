package co.edu.unipamplona.villadent.modules.reminders.infrastructure.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class TransactionSynchronizationAfterCommitExecutorTest {

    private final TransactionSynchronizationAfterCommitExecutor executor =
            new TransactionSynchronizationAfterCommitExecutor();

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void runsImmediatelyWhenThereIsNoTransaction() {
        boolean[] ran = {false};

        executor.execute(() -> ran[0] = true);

        assertThat(ran[0]).isTrue();
    }

    @Test
    void waitsForTheCommitWhenATransactionIsActive() {
        boolean[] ran = {false};
        TransactionSynchronizationManager.initSynchronization();

        executor.execute(() -> ran[0] = true);

        assertThat(ran[0]).isFalse();
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);
        assertThat(ran[0]).isTrue();
    }
}
