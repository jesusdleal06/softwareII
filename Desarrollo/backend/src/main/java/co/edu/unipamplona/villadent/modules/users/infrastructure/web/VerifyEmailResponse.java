package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

/** Answer of a successful confirmation: the account and its new state. */
public record VerifyEmailResponse(String email, boolean verified) {
}
