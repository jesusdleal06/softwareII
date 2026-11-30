package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

/**
 * The two hosts the API treats as the platform, and nothing else: the panel needs
 * them to tell a platform host from a clinic host, and no clinic data belongs here.
 *
 * @param domain      {@code app.platform.domain}, the platform domain itself.
 * @param adminDomain {@code app.platform.admin-domain}, where the platform admin signs in.
 */
public record PlatformDomainResponse(String domain, String adminDomain) {
}
