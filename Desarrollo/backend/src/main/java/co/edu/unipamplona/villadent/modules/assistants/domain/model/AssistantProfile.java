package co.edu.unipamplona.villadent.modules.assistants.domain.model;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Names, photo and description of an assistant. Unlike a dentist there are no academic
 * titles or specialty, and the "Dra." prefix is never stripped from a legacy name.
 */
public record AssistantProfile(String firstName, String secondName, String firstSurname, String secondSurname,
                               String photoUrl, String photoPublicId, String description) {

    private static final Pattern WHITESPACE = Pattern.compile("\\p{javaWhitespace}+");

    static AssistantProfile fromLegacyName(String name) {
        String stripped = WHITESPACE.matcher(name.strip()).replaceAll(" ").trim();
        String[] parts = (stripped.isEmpty() ? name.strip() : stripped).split(" ");
        int count = parts.length;
        return new AssistantProfile(parts[0],
                count >= 4 ? String.join(" ", List.of(parts).subList(1, count - 2)) : null,
                count >= 2 ? parts[count == 2 ? 1 : count - 2] : null,
                count >= 3 ? parts[count - 1] : null, null, null, null);
    }

    public String fullName() {
        return Stream.of(firstName, secondName, firstSurname, secondSurname)
                .filter(Objects::nonNull).filter(part -> !part.isBlank()).collect(Collectors.joining(" "));
    }
}
