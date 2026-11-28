package co.edu.unipamplona.villadent.modules.users.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BootstrapAdminConfiguration {

    @Bean
    public BootstrapAdminSettings bootstrapAdminSettings(
            @Value("${app.bootstrap-admin.enabled:true}") boolean enabled,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password,
            @Value("${BOOTSTRAP_ADMIN_NAME:Auxiliar administrativo}") String name,
            @Value("${BOOTSTRAP_PLATFORM_EMAIL:}") String platformEmail,
            @Value("${BOOTSTRAP_PLATFORM_PASSWORD:}") String platformPassword,
            @Value("${BOOTSTRAP_PLATFORM_NAME:Administrador de plataforma}") String platformName) {
        return new BootstrapAdminSettings(
                enabled, email, password, name, platformEmail, platformPassword, platformName);
    }
}
