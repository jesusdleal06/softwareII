package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailVerificationTokenJpaRepository
        extends JpaRepository<EmailVerificationTokenJpaEntity, Long> {
}
