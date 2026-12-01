package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Answer of both steps of the login.
 *
 * <p>With a second factor configured — or mandatory — the first step answers
 * {@code {mfaRequired: true, challenge: "..."}} and nothing else: no session token is
 * issued before the code. Without it, the answer is the token of always, with
 * {@code mfaRequired: false}. The null fields are left out of the body so the staff
 * screen only has to look at {@code mfaRequired}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserResponse user,
        boolean mfaRequired,
        String challenge) {
}
