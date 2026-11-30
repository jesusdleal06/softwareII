package co.edu.unipamplona.villadent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

// MailSenderAutoConfiguration is excluded on purpose: it would build one global
// JavaMailSender from `spring.mail.*`, and this application has no global sender. The
// mailbox belongs to each clinic (`credenciales_correo`), so the SMTP client builds a
// sender per send from the credentials of the clinic that is writing. A global bean
// would only make it ambiguous which mailbox a send uses, and it would drag a mail
// health indicator that probes that host from /actuator/health.
@SpringBootApplication(exclude = MailSenderAutoConfiguration.class)
@EnableScheduling
public class VilladentAgendaproApplication {

	public static void main(String[] args) {
		SpringApplication.run(VilladentAgendaproApplication.class, args);
	}

}
