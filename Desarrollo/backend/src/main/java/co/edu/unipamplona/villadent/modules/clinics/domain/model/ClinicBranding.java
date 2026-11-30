package co.edu.unipamplona.villadent.modules.clinics.domain.model;

public record ClinicBranding(
        String logoUrl,
        String logoDarkUrl,
        String primaryColor,
        String accentColor,
        String siteDescription) {

    public static ClinicBranding empty() {
        return new ClinicBranding(null, null, null, null, null);
    }
}
