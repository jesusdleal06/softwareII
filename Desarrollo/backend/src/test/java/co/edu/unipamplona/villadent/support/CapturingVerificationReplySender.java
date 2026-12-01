package co.edu.unipamplona.villadent.support;

import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationReplySender;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Test double for the optional WhatsApp courtesy reply: records what the inbound handler answered
 * without calling Meta.
 */
public class CapturingVerificationReplySender implements VerificationReplySender {

    private final List<Reply> replies = new CopyOnWriteArrayList<>();
    private volatile RuntimeException failure;

    @Override
    public void sendReply(String phone, String text) {
        if (failure != null) {
            throw failure;
        }
        replies.add(new Reply(phone, text));
    }

    public List<Reply> replies() {
        return List.copyOf(replies);
    }

    public void failWith(RuntimeException failure) {
        this.failure = failure;
    }

    public void clear() {
        replies.clear();
        failure = null;
    }

    public record Reply(String phone, String text) {
    }
}
