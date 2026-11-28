package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicaJpaRepository extends JpaRepository<ClinicaJpaEntity, Long> {

    Optional<ClinicaJpaEntity> findBySlug(String slug);
}
