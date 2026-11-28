package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicSlugException;
import java.util.Locale;
import java.util.regex.Pattern;

public record ClinicSlug(String value) {

    private static final int MAX_LENGTH = 63;
    private static final Pattern FORMAT = Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$");

    public ClinicSlug {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_LENGTH || !FORMAT.matcher(normalized).matches()) {
            throw new InvalidClinicSlugException();
        }
        value = normalized;
    }
}
