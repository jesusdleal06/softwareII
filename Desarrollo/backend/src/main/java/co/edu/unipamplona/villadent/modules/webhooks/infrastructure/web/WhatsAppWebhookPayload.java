package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppAccountEvent;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The part of the WhatsApp webhook body this module reads: the phone number id of
 * each change, which routes the event to a clinic, the text messages a patient
 * sent, and the account level events. Everything else is ignored, so the shape of
 * the body never breaks the acknowledgement.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WhatsAppWebhookPayload(List<Entry> entry) {

    public WhatsAppWebhookPayload {
        entry = entry == null ? List.of() : List.copyOf(entry);
    }

    public Optional<String> firstPhoneNumberId() {
        for (Entry one : entry) {
            if (one == null || one.changes() == null) {
                continue;
            }
            for (Change change : one.changes()) {
                String phoneNumberId = phoneNumberIdOf(change);
                if (phoneNumberId != null && !phoneNumberId.isBlank()) {
                    return Optional.of(phoneNumberId.trim());
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The account level event of the body, if any. The WABA id comes from the
     * entry and the event name from the change value.
     */
    public Optional<WhatsAppAccountEvent> accountEvent() {
        for (Entry one : entry) {
            if (one == null || one.id() == null || one.id().isBlank() || one.changes() == null) {
                continue;
            }
            for (Change change : one.changes()) {
                if (change == null || change.value() == null
                        || !"account_update".equals(change.field())) {
                    continue;
                }
                String event = change.value().event();
                if (event != null && !event.isBlank()) {
                    return Optional.of(new WhatsAppAccountEvent(one.id().trim(), event.trim()));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Every text message of the body, in the order Meta sent them. A change without
     * messages, or a message of another type, is ignored.
     */
    public List<Message> textMessages() {
        List<Message> found = new ArrayList<>();
        for (Entry one : entry) {
            if (one == null || one.changes() == null) {
                continue;
            }
            for (Change change : one.changes()) {
                if (change == null || change.value() == null || change.value().messages() == null) {
                    continue;
                }
                for (Message message : change.value().messages()) {
                    if (message != null && message.isText()) {
                        found.add(message);
                    }
                }
            }
        }
        return List.copyOf(found);
    }

    public List<WhatsAppDeliveryStatus> deliveryStatuses() {
        List<WhatsAppDeliveryStatus> receipts = new ArrayList<>();
        for (Entry one : entry) {
            if (one == null || one.changes() == null) {
                continue;
            }
            for (Change change : one.changes()) {
                String phoneNumberId = phoneNumberIdOf(change);
                if (phoneNumberId == null || phoneNumberId.isBlank() || change.value().statuses() == null) {
                    continue;
                }
                for (Status receipt : change.value().statuses()) {
                    if (receipt != null && receipt.id() != null && !receipt.id().isBlank()
                            && receipt.status() != null && !receipt.status().isBlank()) {
                        receipts.add(receipt.forPhoneNumber(phoneNumberId.trim()));
                    }
                }
            }
        }
        return List.copyOf(receipts);
    }

    private static String phoneNumberIdOf(Change change) {
        if (change == null || change.value() == null || change.value().metadata() == null) {
            return null;
        }
        return change.value().metadata().phoneNumberId();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(String id, List<Change> changes) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Change(String field, Value value) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Value(Metadata metadata, List<Message> messages, String event, List<Status> statuses) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Metadata(@JsonProperty("phone_number_id") String phoneNumberId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(String from, String type, String id, Text text) {

        public boolean isText() {
            return "text".equals(type)
                    && from != null && !from.isBlank()
                    && text != null && text.body() != null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Status(String id, String status, String timestamp, List<StatusError> errors) {

        WhatsAppDeliveryStatus forPhoneNumber(String phoneNumberId) {
            StatusError error = errors == null || errors.isEmpty() ? null : errors.getFirst();
            return new WhatsAppDeliveryStatus(phoneNumberId, id, status, eventTime(),
                    error == null ? null : error.code(), error == null ? null : error.title());
        }

        private Instant eventTime() {
            try {
                return timestamp == null ? null : Instant.ofEpochSecond(Long.parseLong(timestamp));
            } catch (NumberFormatException | DateTimeException malformed) {
                return null;
            }
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StatusError(Integer code, String title) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Text(String body) {
    }
}
