package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * S4/S5: the platform mailbox — the account of the SaaS — only exists when a user and an
 * application password are configured. Without either of them there is no mailbox, so the
 * callers keep the rule that nothing is sent. The secret is never printed.
 */
class PlatformMailboxTest {

    @Test
    @DisplayName("A user and an application password are what configure the platform mailbox")
    void aUserAndAPasswordConfigureTheMailbox() {
        PlatformMailbox mailbox = PlatformMailbox.from(
                "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
                "no-reply@agendapro.co", "AgendaPro");

        assertThat(mailbox.isConfigured()).isTrue();
        assertThat(mailbox.mailbox()).contains(new EmailMailbox(
                "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
                "no-reply@agendapro.co", "AgendaPro"));
    }

    @Test
    @DisplayName("Without a user there is no platform mailbox, even with a password")
    void withoutAUserThereIsNoMailbox() {
        PlatformMailbox mailbox = PlatformMailbox.from(
                "smtp.gmail.com", 587, "   ", "secreto-de-aplicacion", "no-reply@agendapro.co", "AgendaPro");

        assertThat(mailbox.isConfigured()).isFalse();
        assertThat(mailbox.mailbox()).isEmpty();
    }

    @Test
    @DisplayName("Without an application password there is no platform mailbox, even with a user")
    void withoutAPasswordThereIsNoMailbox() {
        PlatformMailbox mailbox = PlatformMailbox.from(
                "smtp.gmail.com", 587, "plataforma@agendapro.test", "", "no-reply@agendapro.co", "AgendaPro");

        assertThat(mailbox.isConfigured()).isFalse();
        assertThat(mailbox.mailbox()).isEmpty();
    }

    @Test
    @DisplayName("Both values empty is the shipped state: no mailbox at all")
    void theDefaultIsUnconfigured() {
        assertThat(PlatformMailbox.from("smtp.gmail.com", 587, "", "", "", "AgendaPro").isConfigured())
                .isFalse();
    }

    @Test
    @DisplayName("A blank sender falls back to the user, so a message always has a From")
    void aBlankSenderFallsBackToTheUser() {
        PlatformMailbox mailbox = PlatformMailbox.from(
                "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto", "  ", "AgendaPro");

        assertThat(mailbox.mailbox().orElseThrow().from()).isEqualTo("plataforma@agendapro.test");
    }

    @Test
    @DisplayName("The application password is never printed")
    void thePasswordIsNeverPrinted() {
        PlatformMailbox mailbox = PlatformMailbox.from(
                "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
                "no-reply@agendapro.co", "AgendaPro");

        assertThat(mailbox.toString()).doesNotContain("secreto-de-aplicacion").contains("***");
    }
}
