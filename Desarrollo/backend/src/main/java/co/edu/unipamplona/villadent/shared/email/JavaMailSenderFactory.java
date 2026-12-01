package co.edu.unipamplona.villadent.shared.email;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Builds the sender for the mailbox of one clinic. The client asks for it on every
 * send, so a rotated application password is used by the next send without a restart
 * and two clinics can never send through each other's account.
 *
 * <p>It is an interface so tests can hand the client a fake sender and exercise the
 * whole message path without an SMTP server.
 */
@FunctionalInterface
public interface JavaMailSenderFactory {

    JavaMailSender forCredentials(ClinicEmailCredentials credentials);
}
