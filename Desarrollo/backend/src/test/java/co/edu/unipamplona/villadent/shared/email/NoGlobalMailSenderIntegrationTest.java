package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.mail.MailSender;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * S4: there is no global mailbox. The sender is built per send from the credentials of
 * the clinic that writes, so the auto-configured {@code JavaMailSender} of
 * {@code spring.mail.*} must never exist — not even on a deployment that sets it — and
 * with it neither the mail health contributor that would probe that host from
 * {@code /actuator/health}.
 *
 * <p>The context below sets {@code spring.mail.host} on purpose: that property is what
 * {@code MailSenderAutoConfiguration} matches, so without the exclusion of the
 * application class this test would see the global sender and the health indicator.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "spring.mail.host=smtp.localhost.invalid"
})
class NoGlobalMailSenderIntegrationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    @DisplayName("S4: the application boots with no global mail sender and no mail health indicator")
    void thereIsNoGlobalMailSender() {
        assertThat(context.getBeanNamesForType(JavaMailSender.class)).isEmpty();
        assertThat(context.getBeanNamesForType(MailSender.class)).isEmpty();
        assertThat(context.containsBean("mailHealthContributor"))
                .as("the mail health indicator would probe a mailbox that is not the clinic's")
                .isFalse();
        assertThat(context.containsBean("mailHealthIndicator")).isFalse();
    }

    @Test
    @DisplayName("S4: the per-send client of the mailbox is wired, so mail can still be sent")
    void thePerSendClientIsWired() {
        assertThat(context.getBean(SmtpEmailClient.class)).isNotNull();
        assertThat(context.getBean(JavaMailSenderFactory.class)).isNotNull();
    }
}
