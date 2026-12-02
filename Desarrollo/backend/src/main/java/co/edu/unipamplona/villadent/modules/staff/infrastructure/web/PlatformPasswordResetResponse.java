package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

/** The temporary password, answered once and never readable again. */
public record PlatformPasswordResetResponse(String temporaryPassword) {
}
