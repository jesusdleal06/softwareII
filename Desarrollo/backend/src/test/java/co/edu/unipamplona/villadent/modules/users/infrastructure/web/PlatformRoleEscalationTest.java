package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import com.jayway.jsonpath.JsonPath;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class PlatformRoleEscalationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @Autowired private PasswordHasher passwordHasher;
    @Autowired private JdbcTemplate db;

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/users", "/api/v1/staff"})
    @DisplayName("CP-RF14-13: a clinic assistant cannot create a platform account")
    void aClinicAssistantCannotCreateAPlatformAccount(String path) throws Exception {
        String suffix = path.substring(path.lastIndexOf('/') + 1);
        String email = "aux-" + suffix + "@villadent.co";
        users.save(User.create("Aux", email, passwordHasher.hash("clave-segura"), Role.AUXILIAR));
        String token = JsonPath.read(mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"clave-segura\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.token");

        mockMvc.perform(post(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Evil\",\"email\":\"evil-" + suffix
                                + "@villadent.co\",\"password\":\"clave-segura\",\"role\":\"PLATAFORMA\"}"))
                .andExpect(status().is4xxClientError());

        assertThat(db.queryForObject(
                "SELECT count(*) FROM usuarios WHERE correo = ?", Long.class, "evil-" + suffix + "@villadent.co"))
                .isZero();
    }
}
