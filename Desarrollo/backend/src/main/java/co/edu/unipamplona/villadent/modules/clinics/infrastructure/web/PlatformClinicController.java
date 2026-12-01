package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ListPlatformClinicsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ProvisionClinicUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ReleaseClinicDomainUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.SaveClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.SaveClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdatePlatformClinicUseCase;
import co.edu.unipamplona.villadent.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendFirstAssistantVerificationUseCase;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Platform administration: role PLATAFORMA, no clinic in the request (spec 6.0). */
@RestController
@RequestMapping("/api/v1/platform/clinics")
public class PlatformClinicController {

    private final ListPlatformClinicsUseCase listClinics;
    private final ProvisionClinicUseCase provisionClinic;
    private final UpdatePlatformClinicUseCase updateClinic;
    private final ReleaseClinicDomainUseCase releaseClinicDomain;
    private final SaveClinicWhatsAppCredentialsUseCase saveCredentials;
    private final SaveClinicEmailCredentialsUseCase saveEmailCredentials;
    private final ClinicWebMapper mapper;
    private final CurrentUser currentUser;
    private final SendFirstAssistantVerificationUseCase assistantVerification;

    public PlatformClinicController(
            ListPlatformClinicsUseCase listClinics,
            ProvisionClinicUseCase provisionClinic,
            UpdatePlatformClinicUseCase updateClinic,
            ReleaseClinicDomainUseCase releaseClinicDomain,
            SaveClinicWhatsAppCredentialsUseCase saveCredentials,
            SaveClinicEmailCredentialsUseCase saveEmailCredentials,
            ClinicWebMapper mapper,
            CurrentUser currentUser,
            SendFirstAssistantVerificationUseCase assistantVerification) {
        this.listClinics = listClinics;
        this.provisionClinic = provisionClinic;
        this.updateClinic = updateClinic;
        this.releaseClinicDomain = releaseClinicDomain;
        this.saveCredentials = saveCredentials;
        this.saveEmailCredentials = saveEmailCredentials;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.assistantVerification = assistantVerification;
    }

    @GetMapping
    public List<PlatformClinicResponse> list() {
        return listClinics.list().stream().map(mapper::toPlatformResponse).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformClinicResponse create(@Valid @RequestBody CreateClinicRequest request) {
        return mapper.toPlatformResponse(provisionClinic.provision(
                mapper.toProvisionCommand(request, currentUser.userId())));
    }

    @PatchMapping("/{id}")
    public PlatformClinicResponse update(
            @PathVariable long id, @Valid @RequestBody UpdatePlatformClinicRequest request) {
        return mapper.toPlatformResponse(updateClinic.update(id, mapper.toUpdateCommand(request)));
    }

    /**
     * S3: releasing a custom domain keeps its history and leaves the domain free for
     * another clinic, which must verify it again before it serves traffic.
     */
    @PostMapping("/{id}/domains/{domain}/release")
    public PlatformClinicResponse releaseDomain(
            @PathVariable long id, @PathVariable String domain) {
        return mapper.toPlatformResponse(
                releaseClinicDomain.release(id, domain, currentUser.userId()));
    }

    @PutMapping("/{id}/whatsapp")
    public ClinicWhatsAppResponse updateWhatsApp(
            @PathVariable long id, @Valid @RequestBody ClinicWhatsAppRequest request) {
        return mapper.toWhatsAppResponse(saveCredentials.save(
                id, mapper.toWhatsAppCommand(request, currentUser.userId())));
    }

    /**
     * S4: the SMTP mailbox of the clinic. The answer never carries the application
     * password, so the platform screen cannot show the stored secret again.
     */
    @PutMapping("/{id}/email")
    public ClinicEmailResponse updateEmail(
            @PathVariable long id, @Valid @RequestBody ClinicEmailRequest request) {
        return mapper.toEmailResponse(saveEmailCredentials.save(
                id, mapper.toEmailCommand(request, currentUser.userId())));
    }

    /**
     * Reissues the confirmation link of a clinic's pending auxiliary.
     *
     * <p>It is the recovery path of a clinic created from this panel: the staff resend needs an
     * assistant already signed in, and a new clinic only has the pending one, so without this
     * an expired, never delivered or failed invitation would leave that clinic without access.
     * The auxiliary is resolved from the clinic itself, so the caller only needs the {@code id}
     * the creation answered with — even when that answer reported {@code invitationDelivered:
     * false}. {@code 404} when the clinic has no auxiliary at all, {@code 409} when the account
     * already verified its address.
     */
    @PostMapping("/{id}/assistant/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendAssistantVerification(@PathVariable long id) {
        assistantVerification.resendToPendingAssistant(id);
    }
}
