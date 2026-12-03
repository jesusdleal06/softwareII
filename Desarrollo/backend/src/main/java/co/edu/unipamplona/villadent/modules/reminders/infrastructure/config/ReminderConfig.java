package co.edu.unipamplona.villadent.modules.reminders.infrastructure.config;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.AttachManageTokenUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetReminderAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.MarkWhatsAppReconnectionRequiredUseCase;
import co.edu.unipamplona.villadent.modules.reminders.application.CancelReminderService;
import co.edu.unipamplona.villadent.modules.reminders.application.GetReminderStatusService;
import co.edu.unipamplona.villadent.modules.reminders.application.ManageLinkIssuer;
import co.edu.unipamplona.villadent.modules.reminders.application.RecordReminderDeliveryService;
import co.edu.unipamplona.villadent.modules.reminders.application.ReminderDeliveryService;
import co.edu.unipamplona.villadent.modules.reminders.application.ReminderDispatcher;
import co.edu.unipamplona.villadent.modules.reminders.application.ReminderFailureRecorder;
import co.edu.unipamplona.villadent.modules.reminders.application.ScheduleReminderService;
import co.edu.unipamplona.villadent.modules.reminders.application.SendDueRemindersService;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ManageLinkBaseProvider;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ManageTokenGenerator;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderSender;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.CancelReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.GetReminderStatusUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.RecordReminderDeliveryUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.ScheduleReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.infrastructure.security.SecureManageTokenAdapter;
import co.edu.unipamplona.villadent.modules.reminders.infrastructure.transaction.TransactionSynchronizationAfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.reminders.infrastructure.whatsapp.WhatsAppReminderSender;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class ReminderConfig {

    @Bean
    public ManageTokenGenerator manageTokenGenerator() {
        return new SecureManageTokenAdapter();
    }

    @Bean
    @Profile("!e2e")
    public ReminderSender reminderSender(
            @Value("${app.whatsapp.api-url:https://graph.facebook.com/v21.0}") String apiUrl,
            GetClinicWhatsAppCredentialsUseCase clinicCredentials,
            MarkWhatsAppReconnectionRequiredUseCase reconnection, ObjectMapper json) {
        // Only the API base URL is platform wide: number, token, template and language
        // belong to the clinic and are resolved for every send.
        return new WhatsAppReminderSender(apiUrl, clinicCredentials, reconnection, json);
    }

    @Bean
    public ManageLinkIssuer manageLinkIssuer(
            AttachManageTokenUseCase attachManageToken,
            ManageTokenGenerator tokenGenerator,
            ManageLinkBaseProvider manageLinkBase) {
        return new ManageLinkIssuer(attachManageToken, tokenGenerator, manageLinkBase);
    }

    @Bean
    public ReminderDeliveryService reminderDeliveryService(
            ReminderRepository reminders,
            GetReminderAppointmentUseCase appointments,
            ManageLinkIssuer manageLinks,
            ReminderSender sender,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        return new ReminderDeliveryService(reminders, appointments, manageLinks, sender, clock, policy);
    }

    @Bean
    public RecordReminderDeliveryUseCase recordReminderDeliveryUseCase(ReminderRepository reminders) {
        return new RecordReminderDeliveryService(reminders);
    }

    @Bean
    public ReminderFailureRecorder reminderFailureRecorder(
            ReminderRepository reminders,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        return new ReminderFailureRecorder(reminders, clock, policy);
    }

    @Bean
    public AfterCommitExecutor afterCommitExecutor() {
        return new TransactionSynchronizationAfterCommitExecutor();
    }

    @Bean
    public ReminderDispatcher reminderDispatcher(
            ReminderDeliveryService delivery,
            ReminderFailureRecorder failures) {
        return new ReminderDispatcher(delivery, failures);
    }

    @Bean
    public CancelReminderUseCase cancelReminderUseCase(ReminderRepository reminders) {
        return new CancelReminderService(reminders);
    }

    @Bean
    public ScheduleReminderUseCase scheduleReminderUseCase(
            GetReminderAppointmentUseCase appointments,
            ReminderRepository reminders,
            ReminderDispatcher dispatcher,
            AfterCommitExecutor afterCommit,
            CancelReminderUseCase cancelReminder,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        return new ScheduleReminderService(
                appointments, reminders, dispatcher, afterCommit, cancelReminder, clock, policy);
    }

    @Bean
    public SendDueRemindersUseCase sendDueRemindersUseCase(
            ReminderRepository reminders,
            ReminderDispatcher dispatcher,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        return new SendDueRemindersService(reminders, dispatcher, clock, policy);
    }

    @Bean
    public GetReminderStatusUseCase getReminderStatusUseCase(ReminderRepository reminders) {
        return new GetReminderStatusService(reminders);
    }
}
