package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.MfaTestClient;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The switch that makes the second factor mandatory, on ({@code app.mfa.enforced=true}):
 * an auxiliary and a platform administrator that have no factor are stopped at the
 * challenge, a dentist without a factor signs in as always because the factor is
 * optional for that role.
 *
 * <p>With the switch off — the default, and the other integration tests — nobody
 * without a factor is asked for one.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.mfa.enforced=true"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class MfaEnforcedLoginIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    private User createUser(Role role) {
        return users.save(User.create(
                "Usuario sin factor", MfaTestClient.uniqueEmail(role.name().toLowerCase()),
                passwordHasher.hash(MfaTestClient.PASSWORD), role));
    }

    @Test
    @DisplayName("Con el interruptor encendido un auxiliar sin factor queda en el desafío")
    void anAuxiliarWithoutFactorIsAsked() throws Exception {
        User user = createUser(Role.AUXILIAR);

        MfaTestClient.login(mockMvc, user.email())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.challenge").isNotEmpty())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("Con el interruptor encendido el administrador de plataforma sin factor queda en el desafío")
    void aPlatformAdminWithoutFactorIsAsked() throws Exception {
        User platform = createUser(Role.PLATAFORMA);

        MfaTestClient.login(mockMvc, platform.email())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.challenge").isNotEmpty())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("Con el interruptor encendido un odontólogo sin factor entra normal: para su rol es opcional")
    void anOdontologoWithoutFactorSignsIn() throws Exception {
        User dentist = createUser(Role.ODONTOLOGO);

        MfaTestClient.login(mockMvc, dentist.email())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(false))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }
}
