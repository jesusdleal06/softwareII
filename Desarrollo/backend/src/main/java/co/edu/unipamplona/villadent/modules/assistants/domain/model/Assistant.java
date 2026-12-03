package co.edu.unipamplona.villadent.modules.assistants.domain.model;

import co.edu.unipamplona.villadent.modules.assistants.domain.error.InvalidAssistantDataException;
import java.util.Objects;

/**
 * Profile of the AUXILIAR role. It never creates a dentist record: the assistant is her
 * own person in the public team, with names, photo and description only.
 */
public final class Assistant {

    public static final String NAME_REQUIRED = "El nombre de la auxiliar es obligatorio.";
    public static final String POSITION_REQUIRED = "El cargo es obligatorio.";
    public static final String POSITION_TOO_LONG = "El cargo no puede superar 80 caracteres.";
    private static final int MAX_POSITION_LENGTH = 80;
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    private final Long id;
    private final AssistantProfile profile;
    private final Long userId;
    private final boolean active;

    public Assistant(Long id, AssistantProfile profile, Long userId, boolean active) {
        this.id = id;
        this.profile = profile;
        this.userId = userId;
        this.active = active;
    }

    public static Assistant create(String name, Long userId) {
        return new Assistant(null, AssistantProfile.fromLegacyName(requireName(name)), userId, true);
    }

    public Assistant changeActive(boolean active) {
        return new Assistant(id, profile, userId, active);
    }

    /** Staff-managed rename. Keeps the position, the photo and the description intact. */
    public Assistant changeIdentity(String name) {
        AssistantProfile legacy = AssistantProfile.fromLegacyName(requireName(name));
        return withProfile(new AssistantProfile(legacy.firstName(), legacy.secondName(), legacy.firstSurname(),
                legacy.secondSurname(), profile.photoUrl(), profile.photoPublicId(), profile.description(),
                profile.position()));
    }

    public Assistant updateProfile(String firstName, String secondName, String firstSurname, String secondSurname,
                                   String position, String description) {
        firstName = require(firstName, "El primer nombre es obligatorio.");
        firstSurname = require(firstSurname, "El primer apellido es obligatorio.");
        if (description != null && description.codePointCount(0, description.length()) > MAX_DESCRIPTION_LENGTH) {
            throw new InvalidAssistantDataException("La descripción no puede superar 500 caracteres.");
        }
        if (description == null || description.isBlank()) {
            throw new InvalidAssistantDataException("La descripción es obligatoria.");
        }
        position = require(position, POSITION_REQUIRED);
        if (position.codePointCount(0, position.length()) > MAX_POSITION_LENGTH) {
            throw new InvalidAssistantDataException(POSITION_TOO_LONG);
        }
        return withProfile(new AssistantProfile(firstName, normalizeOptional(secondName), firstSurname,
                normalizeOptional(secondSurname), profile.photoUrl(), profile.photoPublicId(), description.strip(),
                position));
    }

    public Assistant replacePhoto(String url, String publicId) {
        return withProfile(new AssistantProfile(profile.firstName(), profile.secondName(), profile.firstSurname(),
                profile.secondSurname(), url, publicId, profile.description(), profile.position()));
    }

    private Assistant withProfile(AssistantProfile updated) {
        return new Assistant(id, updated, userId, active);
    }

    private static String require(String value, String message) {
        String normalized = normalizeOptional(value);
        if (normalized == null) {
            throw new InvalidAssistantDataException(message);
        }
        return normalized;
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidAssistantDataException(NAME_REQUIRED);
        }
        return name;
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().replaceAll("\\s+", " ");
    }

    public Long id() {
        return id;
    }

    public String name() {
        return profile.fullName();
    }

    public AssistantProfile profile() {
        return profile;
    }

    public Long userId() {
        return userId;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Assistant assistant)) {
            return false;
        }
        return Objects.equals(id, assistant.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
