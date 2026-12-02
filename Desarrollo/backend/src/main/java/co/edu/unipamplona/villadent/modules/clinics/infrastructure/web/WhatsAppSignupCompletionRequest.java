package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record WhatsAppSignupCompletionRequest(
        @NotBlank @Size(max = 40) String intentId,
        @NotBlank @Size(max = 200) String state,
        @NotBlank String code,
        @NotBlank @Size(max = 40) String wabaId,
        @NotBlank @Size(max = 40) String phoneNumberId,
        @Size(max = 40) String businessId,
        @NotNull @Pattern(regexp = "\\d{6}", message = "El PIN debe tener 6 dígitos.")
        String pin
) {
}
