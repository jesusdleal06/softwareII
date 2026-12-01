package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase;
import co.edu.unipamplona.villadent.support.PublicBookingTestSupport;
import jakarta.servlet.ServletException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@Import({
    TestcontainersConfiguration.class,
    WhatsAppWebhookFailureIntegrationTest.FailingInboundConfiguration.class
})
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
class WhatsAppWebhookFailureIntegrationTest {

    private static final String WEBHOOK = "/api/v1/public/whatsapp/webhook";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CP-RF02-11: an infrastructure failure of the verification is not swallowed")
    void infrastructureFailureIsNotSwallowed() {
        byte[] payload = PublicBookingTestSupport.payload(
                        "573001234567", "Mi código de verificación Villadent es 482913")
                .getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> mockMvc.perform(post(WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", PublicBookingTestSupport.signature(payload))
                        .content(payload)))
                .isInstanceOf(ServletException.class);
    }

    @Test
    @DisplayName("CP-RF02-11: a signed payload that matches nothing still answers 200")
    void signedPayloadThatMatchesNothingAnswersOk() throws Exception {
        byte[] payload = "{\"object\":\"whatsapp_business_account\",\"entry\":[]}"
                .getBytes(StandardCharsets.UTF_8);

        mockMvc.perform(post(WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", PublicBookingTestSupport.signature(payload))
                        .content(payload))
                .andExpect(status().isOk());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingInboundConfiguration {

        @Bean
        @Primary
        ReceiveInboundMessageUseCase failingInbound() {
            return command -> {
                throw new IllegalStateException("verification database is down");
            };
        }
    }
}
