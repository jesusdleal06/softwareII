package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

public record PlatformClinicResponse(
        Long id,
        String slug,
        String name,
        String shortName,
        String timeZone,
        String countryCode,
        boolean active,
        String customDomain) {
}
