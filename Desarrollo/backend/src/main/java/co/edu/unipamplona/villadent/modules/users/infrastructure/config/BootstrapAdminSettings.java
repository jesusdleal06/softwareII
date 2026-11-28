package co.edu.unipamplona.villadent.modules.users.infrastructure.config;

public record BootstrapAdminSettings(
        boolean enabled,
        String email,
        String password,
        String name,
        String platformEmail,
        String platformPassword,
        String platformName) {

    public BootstrapAdminSettings(boolean enabled, String email, String password, String name) {
        this(enabled, email, password, name, null, null, null);
    }
}
