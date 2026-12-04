package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicBranding;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase.PublicClinicProfile;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationUrlProvider;
import co.edu.unipamplona.villadent.shared.email.EmailBrand;
import co.edu.unipamplona.villadent.shared.email.EmailLogoLoader;
import co.edu.unipamplona.villadent.shared.email.InlineImage;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Resolves the brand a mail of the account wears: the clinic of the account when it has
 * one, and AgendaPro in black and white for the platform's own accounts.
 *
 * <p>The logo of the clinic is downloaded and carried inline, because a mail client blocks
 * remote images by default and a header without a logo looks broken. The hosts it may be
 * read from are the clinic's own site and Cloudinary (where the settings upload stores
 * it); any other address is ignored, since the mail sends in the background and must not
 * become a way to read arbitrary hosts. When the logo cannot be read the mail still goes,
 * with the name of the clinic in place of the image.
 */
public class ClinicEmailBrandResolver implements EmailBrands {

    /** Every uploaded logo lands here ({@code shared.cloudinary.CloudinaryClient}). */
    private static final String CLOUDINARY_HOST = "res.cloudinary.com";

    private final GetPublicClinicProfileUseCase clinics;
    private final EmailVerificationUrlProvider siteUrls;
    private final EmailLogoLoader logos;
    private final String assetBaseUrl;

    public ClinicEmailBrandResolver(
            GetPublicClinicProfileUseCase clinics,
            EmailVerificationUrlProvider siteUrls,
            EmailLogoLoader logos,
            String assetBaseUrl) {
        this.clinics = clinics;
        this.siteUrls = siteUrls;
        this.logos = logos;
        this.assetBaseUrl = assetBaseUrl == null ? "" : assetBaseUrl.trim();
    }

    @Override
    public EmailBrand forUser(User user) {
        Long clinicId = user.clinicId();
        if (clinicId == null) {
            return EmailBrand.agendapro();
        }
        PublicClinicProfile profile;
        try {
            profile = clinics.getById(clinicId);
        } catch (RuntimeException missing) {
            // A mail is not the place to fail for a brand: the platform identity still
            // lets the account confirm or reset its password.
            return EmailBrand.agendapro();
        }
        ClinicBranding branding = profile.branding() == null
                ? ClinicBranding.empty()
                : profile.branding();
        return EmailBrand.clinic(
                profile.clinic().shortName(),
                logo(branding.logoUrl(), clinicId),
                branding.primaryColor(),
                branding.accentColor());
    }

    private InlineImage logo(String logoUrl, long clinicId) {
        String url = absoluteLogoUrl(logoUrl, clinicId);
        if (url == null) {
            return null;
        }
        return logos.load(url, allowedHosts(clinicId)).orElse(null);
    }

    /** The absolute address of the logo, resolving a site path against the clinic's site. */
    private String absoluteLogoUrl(String logoUrl, long clinicId) {
        if (logoUrl == null || logoUrl.isBlank()) {
            return null;
        }
        String value = logoUrl.trim();
        if (value.startsWith("https://") || value.startsWith("http://")) {
            return value;
        }
        boolean siteRelative = value.startsWith("/")
                && !value.startsWith("//")
                && !value.startsWith("/\\");
        if (!siteRelative) {
            return null;
        }
        return siteBaseUrl(clinicId).map(base -> base + value).orElse(null);
    }

    /**
     * The public site of the clinic. {@code app.email.asset-base-url} overrides it outside
     * production —the same development shim as {@code app.email.verification-url}— and the
     * confirmation link of the account names that site otherwise: the logo lives next to
     * the page the link opens.
     */
    private Optional<String> siteBaseUrl(long clinicId) {
        if (!assetBaseUrl.isEmpty()) {
            return Optional.of(withoutTrailingSlash(assetBaseUrl));
        }
        try {
            URI confirmation = URI.create(siteUrls.confirmationUrlFor(clinicId));
            return Optional.of(confirmation.getScheme() + "://" + confirmation.getAuthority());
        } catch (RuntimeException absent) {
            return Optional.empty();
        }
    }

    private Set<String> allowedHosts(long clinicId) {
        return siteBaseUrl(clinicId)
                .map(URI::create)
                .map(URI::getHost)
                .filter(host -> host != null && !host.isBlank())
                .map(host -> host.toLowerCase(Locale.ROOT))
                .map(host -> host.equals(CLOUDINARY_HOST)
                        ? Set.of(CLOUDINARY_HOST)
                        : Set.of(host, CLOUDINARY_HOST))
                .orElse(Set.of(CLOUDINARY_HOST));
    }

    private static String withoutTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
