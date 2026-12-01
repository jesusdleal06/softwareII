package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Reset of the second factor of a staff member of the clinic of the session: the
 * auxiliary's way to unblock somebody that lost the phone and the recovery codes.
 * The account is looked up inside the clinic of the caller, so an account of another
 * clinic simply does not exist for it.
 */
public interface ResetUserMfaUseCase {

    void reset(Long userId);
}
