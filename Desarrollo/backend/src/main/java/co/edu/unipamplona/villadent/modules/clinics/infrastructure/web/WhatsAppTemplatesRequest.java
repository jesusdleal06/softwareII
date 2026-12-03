package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WhatsAppTemplatesRequest(
        @Size(max = 120) String reminderTemplate,
        @Size(max = 120) String confirmationTemplate,
        @Size(max = 120) String verificationTemplate,
        @NotBlank @Size(max = 10) String templateLanguage
) {
}
