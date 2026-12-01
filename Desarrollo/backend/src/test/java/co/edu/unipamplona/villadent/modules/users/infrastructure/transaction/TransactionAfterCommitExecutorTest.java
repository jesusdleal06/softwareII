package co.edu.unipamplona.villadent.modules.users.infrastructure.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The confirmation mail must not leave for an account whose transaction rolled back, so
 * the send is registered as a transaction synchronization.
 */
class TransactionAfterCommitExecutorTest {

    @Test
    @DisplayName("The action waits for the commit of the transaction")
    void runsAfterCommit() {
        List<String> sent = new ArrayList<>();
        TransactionSynchronizationManager.initSynchronization();
        try {
            new TransactionAfterCommitExecutor().execute(() -> sent.add("mail"));

            assertThat(sent).as("nothing leaves before the commit").isEmpty();

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);

            assertThat(sent).containsExactly("mail");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Without a transaction the action runs right away")
    void runsImmediatelyWithoutATransaction() {
        List<String> sent = new ArrayList<>();

        new TransactionAfterCommitExecutor().execute(() -> sent.add("mail"));

        assertThat(sent).containsExactly("mail");
    }
}
