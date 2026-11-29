package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Optional;

/**
 * The part of the WhatsApp webhook body this task reads: the phone number id of
 * each change, which routes the event to a clinic. Everything else is ignored,
 * so the shape of the body never breaks the acknowledgement.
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
    public record Value(Metadata metadata) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Metadata(@JsonProperty("phone_number_id") String phoneNumberId) {
    }
}
