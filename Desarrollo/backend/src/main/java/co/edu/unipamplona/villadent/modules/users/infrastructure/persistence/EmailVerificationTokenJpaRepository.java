package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailVerificationTokenJpaRepository
        extends JpaRepository<EmailVerificationTokenJpaEntity, Long> {

    Optional<EmailVerificationTokenJpaEntity> findByTokenHash(String tokenHash);

    /**
     * The conditional update is the single use rule: two confirmations with the same
     * link run it at once and only one of them changes a row.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            update tokens_verificacion_correo
               set usado_en = :now
             where hash_token = :hash
               and usado_en is null
               and expira_en > :now
            """, nativeQuery = true)
    int markUsed(@Param("hash") String tokenHash, @Param("now") Instant now);
}
