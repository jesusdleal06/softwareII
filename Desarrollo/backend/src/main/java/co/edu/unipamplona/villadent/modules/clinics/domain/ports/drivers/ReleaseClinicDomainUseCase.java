package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

/**
 * S3: a custom domain is only released from the platform administration, and the
 * release keeps the claim as history instead of deleting it. A released domain is
 * free for another clinic, which must verify it again before it serves traffic.
 */
public interface ReleaseClinicDomainUseCase {

    /** Releases the current claim of the clinic; {@code releasedBy} is the platform user. */
    PlatformClinicSummary release(long clinicId, String domain, long releasedBy);
}
