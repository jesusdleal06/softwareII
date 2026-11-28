package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import jakarta.validation.constraints.Size;

/** Exactly one of the two fields must be present. */
public record UpdatePlatformClinicRequest(
        Boolean active,
        @Size(max = 253, message = "El dominio personalizado no es válido.")
        String customDomain) {
}
