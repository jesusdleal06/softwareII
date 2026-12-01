package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.assistants.domain.model.AssistantProfile;

/** One assistant as the API exposes her: the account link plus her public profile. */
public record AssistantResult(Long id, String name, Long userId, boolean active, AssistantProfile profile) {
    public AssistantResult(Long id, String name, Long userId, boolean active) {
        this(id, name, userId, active, null);
    }
}
