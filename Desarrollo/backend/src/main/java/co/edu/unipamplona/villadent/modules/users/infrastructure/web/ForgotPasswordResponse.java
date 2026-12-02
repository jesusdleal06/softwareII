package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

/**
 * The same answer for a registered address, an unknown one and an address of another
 * clinic, so the request never reveals whether an account exists.
 */
public record ForgotPasswordResponse(String message) {

    public static final String MESSAGE =
            "Si el correo está registrado, te enviamos un enlace para restablecer la contraseña.";
}
