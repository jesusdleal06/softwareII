package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenJpaRepository
        extends JpaRepository<PasswordResetTokenJpaEntity, Long> {
}
