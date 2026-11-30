package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicBranding;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.EmailCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface ClinicPersistenceMapper {

    Clinic toDomain(ClinicaJpaEntity entity);

    ClinicBranding toBranding(ConfiguracionClinicaJpaEntity entity);

    WhatsAppCredentials toCredentials(CredencialesWhatsappJpaEntity entity);

    @org.mapstruct.Mapping(target = "clinicId", ignore = true)
    void updateCredentials(WhatsAppCredentials credentials, @MappingTarget CredencialesWhatsappJpaEntity entity);

    EmailCredentials toEmailCredentials(CredencialesCorreoJpaEntity entity);

    @org.mapstruct.Mapping(target = "clinicId", ignore = true)
    void updateEmailCredentials(EmailCredentials credentials, @MappingTarget CredencialesCorreoJpaEntity entity);

    default ClinicSlug toClinicSlug(String slug) {
        return new ClinicSlug(slug);
    }

    default ClinicSchedule toSchedule(List<HorarioClinicaJpaEntity> rows) {
        Map<Integer, List<ClinicShift>> shiftsByDay = new TreeMap<>();
        for (HorarioClinicaJpaEntity row : rows) {
            if (!row.isActive()) {
                continue;
            }
            shiftsByDay.computeIfAbsent(row.getDayOfWeek(), day -> new ArrayList<>())
                    .add(new ClinicShift(row.getShiftName(), row.getStart(), row.getEnd()));
        }
        List<ClinicDaySchedule> days = shiftsByDay.entrySet().stream()
                .map(entry -> new ClinicDaySchedule(entry.getKey(), entry.getValue()))
                .toList();
        return new ClinicSchedule(days);
    }
}
