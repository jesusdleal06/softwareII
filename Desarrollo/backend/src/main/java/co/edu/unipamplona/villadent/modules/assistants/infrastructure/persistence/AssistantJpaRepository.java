package co.edu.unipamplona.villadent.modules.assistants.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantJpaRepository extends JpaRepository<AssistantJpaEntity, Long> {

    Optional<AssistantJpaEntity> findByUserId(Long userId);
}
