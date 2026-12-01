package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The part of the WhatsApp webhook body this module reads: the phone number id of
 * each change, which routes the event to a clinic, and the text messages a patient
 * sent. Everything else is ignored, so the shape of the body never breaks the
 * acknowledgement.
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

    private static String phoneNumberIdOf(Change change) {
        if (change == null || change.value() == null || change.value().metadata() == null) {
            return null;
        }
        return change.value().metadata().phoneNumberId();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(List<Change> changes) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Change(Value value) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Value(Metadata metadata, List<Message> messages) {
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
    public record Text(String body) {
    }
}
