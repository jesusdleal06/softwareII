package co.edu.unipamplona.villadent.modules.dentists.infrastructure.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.procedures.domain.model.Procedure;
import co.edu.unipamplona.villadent.modules.procedures.domain.ports.drivens.ProcedureRepository;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * A new clinic must be able to take appointments without configuring each dentist:
 * the dentist inherits the clinic's opening hours when its creation carries no schedule.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class DentistScheduleInheritanceIntegrationTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private ProcedureRepository procedures;

    private String tokenFor(Role role) throws Exception {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@villadent.co";
        users.save(User.create("Usuario de prueba", email, passwordHasher.hash("clave-segura"), role));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"clave-segura"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private long createDentist(String token, String body) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/dentists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        Number id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    /** Monday to Friday: the clinic works both shifts. */
    private LocalDate nextWorkingDay() {
        LocalDate date = LocalDate.now(Clock.system(BOGOTA)).plusDays(1);
        while (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            date = date.plusDays(1);
        }
        return date;
    }

    @Test
    @DisplayName("A dentist created without a schedule inherits the clinic hours and becomes bookable")
    void createdDentistInheritsTheClinicHoursAndBecomesBookable() throws Exception {
        String token = tokenFor(Role.AUXILIAR);
        long dentistId = createDentist(token, """
                {"name":"Dra. Laura Villamizar","specialty":"Odontología general"}
                """);

        mockMvc.perform(get("/api/v1/dentists/{id}/schedules", dentistId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$[0].start").value("08:00:00"))
                .andExpect(jsonPath("$[0].end").value("12:00:00"))
                .andExpect(jsonPath("$[1].dayOfWeek").value(1))
                .andExpect(jsonPath("$[1].start").value("14:00:00"))
                .andExpect(jsonPath("$[1].end").value("18:00:00"))
                .andExpect(jsonPath("$[?(@.dayOfWeek == 6)]").isEmpty())
                .andExpect(jsonPath("$[10].dayOfWeek").value(7))
                .andExpect(jsonPath("$[10].start").value("08:00:00"))
                .andExpect(jsonPath("$[10].end").value("13:00:00"));

        Procedure procedure = procedures.save(Procedure.create("Limpieza " + UUID.randomUUID(), 30));
        mockMvc.perform(get("/api/v1/public/availability")
                        .param("dentistId", String.valueOf(dentistId))
                        .param("date", nextWorkingDay().toString())
                        .param("procedureId", String.valueOf(procedure.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots", hasItem("08:00")))
                .andExpect(jsonPath("$.slots", hasItem("14:00")));
    }

    @Test
    @DisplayName("A dentist created with an explicit schedule keeps exactly that schedule")
    void createdDentistWithAnExplicitScheduleKeepsIt() throws Exception {
        String token = tokenFor(Role.AUXILIAR);
        long dentistId = createDentist(token, """
                {"name":"Dr. Andrés Peña","specialty":"Ortodoncia",
                 "schedules":[{"dayOfWeek":3,"start":"09:00","end":"11:00"}]}
                """);

        mockMvc.perform(get("/api/v1/dentists/{id}/schedules", dentistId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dayOfWeek").value(3))
                .andExpect(jsonPath("$[0].start").value("09:00:00"))
                .andExpect(jsonPath("$[0].end").value("11:00:00"));
    }
}
