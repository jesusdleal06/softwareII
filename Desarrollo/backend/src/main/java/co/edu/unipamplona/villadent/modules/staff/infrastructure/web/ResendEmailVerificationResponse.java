package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

/** Answer of a resend: the account that received a new link. */
public record ResendEmailVerificationResponse(String email, boolean sent) {
}
