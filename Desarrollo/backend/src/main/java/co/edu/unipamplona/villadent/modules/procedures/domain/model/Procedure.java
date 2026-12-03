package co.edu.unipamplona.villadent.modules.procedures.domain.model;

import co.edu.unipamplona.villadent.modules.procedures.domain.error.InvalidProcedureDataException;
import java.util.LinkedHashSet;
import java.util.List;

public final class Procedure {

    /** Shortest and longest duration the auxiliary can write, in minutes (CP-RF12-02). */
    public static final int MIN_DURATION_MINUTES = 5;
    public static final int MAX_DURATION_MINUTES = 480;
    public static final String INVALID_DURATION_MESSAGE =
            "La duración del procedimiento debe estar entre 5 y 480 minutos.";

    private final Long id;
    private final String name;
    private final int durationMinutes;
    private final boolean active;
    private final List<Long> dentistIds;

    public Procedure(Long id, String name, int durationMinutes, boolean active) {
        this(id, name, durationMinutes, active, List.of());
    }

    public Procedure(Long id, String name, int durationMinutes, boolean active, List<Long> dentistIds) {
        if (name == null || name.isBlank()) {
            throw new InvalidProcedureDataException("El nombre del procedimiento es obligatorio.");
        }
        if (durationMinutes < MIN_DURATION_MINUTES || durationMinutes > MAX_DURATION_MINUTES) {
            throw new InvalidProcedureDataException(INVALID_DURATION_MESSAGE);
        }
        this.id = id;
        this.name = name.trim().replaceAll("\\s+", " ");
        this.durationMinutes = durationMinutes;
        this.active = active;
        this.dentistIds = normalize(dentistIds);
    }

    public static Procedure create(String name, int durationMinutes) {
        return new Procedure(null, name, durationMinutes, true);
    }

    public static Procedure create(String name, int durationMinutes, List<Long> dentistIds) {
        return new Procedure(null, name, durationMinutes, true, dentistIds);
    }

    public Procedure changeActive(boolean active) {
        return new Procedure(id, name, durationMinutes, active, dentistIds);
    }

    public Procedure changeDentists(List<Long> dentistIds) {
        return new Procedure(id, name, durationMinutes, active, dentistIds);
    }

    private static List<Long> normalize(List<Long> dentistIds) {
        if (dentistIds == null || dentistIds.isEmpty()) {
            return List.of();
        }
        return List.copyOf(new LinkedHashSet<>(dentistIds));
    }

    public Long id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int durationMinutes() {
        return durationMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public List<Long> dentistIds() {
        return dentistIds;
    }
}
