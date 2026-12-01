package co.edu.unipamplona.villadent.shared.email;

import org.springframework.mail.javamail.JavaMailSender;

/**
 * Builds the sender for one mailbox. The client asks for it on every send, so a rotated
 * application password is used by the next send without a restart and two mailboxes can
 * never send through each other's account.
 *
 * <p>The mailbox is {@link EmailMailbox}, not the clinic credentials: {@code shared}
 * holds no model of a module, and the platform mailbox travels through the same path.
 *
 * <p>It is an interface so tests can hand the client a fake sender and exercise the
 * whole message path without an SMTP server.
 */
@FunctionalInterface
public interface JavaMailSenderFactory {

    JavaMailSender forMailbox(EmailMailbox mailbox);
}
