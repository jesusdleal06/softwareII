package co.edu.unipamplona.villadent.support;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderMessage;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderSender;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

public class CapturingReminderSender implements ReminderSender {

    private final List<ReminderMessage> messages = new CopyOnWriteArrayList<>();
    private final List<Long> clinicIds = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong();
    private final List<String> messageIds = new CopyOnWriteArrayList<>();
    private volatile RuntimeException failure;
    private volatile Long failingClinicId;

    @Override
    public String send(ReminderMessage message) {
        Long clinicId = TenantContext.currentClinicId().orElse(null);
        clinicIds.add(clinicId);
        if (failure != null && (failingClinicId == null || failingClinicId.equals(clinicId))) {
            throw failure;
        }
        messages.add(message);
        String id = "wamid.fake." + sequence.incrementAndGet();
        messageIds.add(id);
        return id;
    }

    public List<String> messageIds() {
        return List.copyOf(messageIds);
    }

    public List<ReminderMessage> messages() {
        return List.copyOf(messages);
    }

    /** Clinics whose reminders reached the sender, in order. */
    public List<Long> clinicIds() {
        return List.copyOf(clinicIds);
    }

    /** Fails only for one clinic, so another clinic's delivery must still succeed. */
    public void failForClinic(Long clinicId, RuntimeException exception) {
        this.failingClinicId = clinicId;
        this.failure = exception;
    }

    public void failWith(RuntimeException exception) {
        this.failure = exception;
    }

    public void succeed() {
        this.failure = null;
        this.failingClinicId = null;
    }

    public void clear() {
        messages.clear();
        messageIds.clear();
        clinicIds.clear();
        failure = null;
        failingClinicId = null;
    }
}
