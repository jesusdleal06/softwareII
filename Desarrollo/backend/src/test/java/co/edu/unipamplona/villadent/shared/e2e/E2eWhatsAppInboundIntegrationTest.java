package co.edu.unipamplona.villadent.shared.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.verification.domain.model.VerificationState;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import com.jayway.jsonpath.JsonPath;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("e2e")
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
@AutoConfigureMockMvc
class E2eWhatsAppInboundIntegrationTest {

    private static final String CODE_REQUESTS = "/api/v1/public/phone-verifications";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VerificationCodeRepository verificationCodes;

    @Test
    @DisplayName("CP-RF02-04: the e2e inbound endpoint verifies like the webhook")
    void e2eInboundVerifiesThePhone() throws Exception {
        String phone = "3" + ThreadLocalRandom.current().nextInt(100_000_000, 1_000_000_000);

        MvcResult started = mockMvc.perform(post(CODE_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\"}".formatted(phone)))
                .andExpect(status().isCreated())
                .andReturn();
        String body = started.getResponse().getContentAsString();
        String verificationId = JsonPath.read(body, "$.verificationId");
        String code = JsonPath.read(body, "$.code");

        mockMvc.perform(post(E2eWhatsAppInboundController.PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\",\"text\":\"Mi código de verificación Villadent es %s\"}"
                                .formatted(phone, code)))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")));

        assertThat(TenantContext.callWith(TenantContext.DEFAULT_CLINIC_ID,
                        () -> verificationCodes.findLatestByPhone(phone).orElseThrow().state()))
                .isEqualTo(VerificationState.VERIFIED);

        mockMvc.perform(post(CODE_REQUESTS + "/{verificationId}/token", verificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationToken").isString());
    }
}
