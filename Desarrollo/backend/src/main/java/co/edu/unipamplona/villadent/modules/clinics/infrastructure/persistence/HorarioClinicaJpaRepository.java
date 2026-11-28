package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HorarioClinicaJpaRepository extends JpaRepository<HorarioClinicaJpaEntity, Long> {

    List<HorarioClinicaJpaEntity> findByClinicIdOrderByDayOfWeekAscStartAsc(Long clinicId);
}
