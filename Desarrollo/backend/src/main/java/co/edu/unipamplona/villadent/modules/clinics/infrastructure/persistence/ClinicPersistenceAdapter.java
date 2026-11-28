package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicBranding;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ReminderTimes;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class ClinicPersistenceAdapter implements ClinicRepository {

    private final ClinicaJpaRepository clinics;
    private final ConfiguracionClinicaJpaRepository configurations;
    private final HorarioClinicaJpaRepository schedules;
    private final CredencialesWhatsappJpaRepository credentials;
    private final ClinicPersistenceMapper mapper;

    public ClinicPersistenceAdapter(
            ClinicaJpaRepository clinics,
            ConfiguracionClinicaJpaRepository configurations,
            HorarioClinicaJpaRepository schedules,
            CredencialesWhatsappJpaRepository credentials,
            ClinicPersistenceMapper mapper) {
        this.clinics = clinics;
        this.configurations = configurations;
        this.schedules = schedules;
        this.credentials = credentials;
        this.mapper = mapper;
    }

    @Override
    public Optional<Clinic> findBySlug(String slug) {
        return clinics.findBySlug(slug).map(mapper::toDomain);
    }

    @Override
    public Optional<Clinic> findByDomain(String domain) {
        return clinics.findByVerifiedDomain(domain).map(mapper::toDomain);
    }

    @Override
    public List<String> findVerifiedDomains() {
        return clinics.findVerifiedDomains();
    }

    @Override
    public boolean isRegisteredDomain(String domain) {
        return clinics.domainExists(domain);
    }

    @Override
    public Optional<Clinic> findById(Long id) {
        return clinics.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Clinic> findAllActive() {
        return clinics.findByActiveTrueOrderByIdAsc().stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public ClinicSchedule findSchedule(Long clinicId) {
        List<HorarioClinicaJpaEntity> rows =
                schedules.findByClinicIdOrderByDayOfWeekAscStartAsc(clinicId);
        return mapper.toSchedule(rows);
    }

    @Override
    public ClinicBranding findBranding(Long clinicId) {
        return configurations.findById(clinicId)
                .map(mapper::toBranding)
                .orElseGet(ClinicBranding::empty);
    }

    @Override
    public String findPrivacyPolicy(Long clinicId) {
        return configurations.findById(clinicId)
                .map(ConfiguracionClinicaJpaEntity::getPrivacyPolicy)
                .orElse(null);
    }

    @Override
    public ReminderTimes findReminderTimes(Long clinicId) {
        return configurations.findById(clinicId)
                .map(configuration -> new ReminderTimes(
                        configuration.getReminderDayBefore(),
                        configuration.getReminderSameDay()))
                .orElseGet(ReminderTimes::defaults);
    }

    @Override
    public Optional<String> findPrimaryDomain(Long clinicId) {
        return clinics.findPrimaryVerifiedDomain(clinicId);
    }

    @Override
    public Optional<WhatsAppCredentials> findWhatsAppCredentials(Long clinicId) {
        return credentials.findById(clinicId).map(mapper::toCredentials);
    }

    @Override
    public void saveWhatsAppCredentials(Long clinicId, WhatsAppCredentials whatsapp) {
        CredencialesWhatsappJpaEntity entity = credentials.findById(clinicId)
                .orElseGet(CredencialesWhatsappJpaEntity::new);
        entity.setClinicId(clinicId);
        mapper.updateCredentials(whatsapp, entity);
        credentials.save(entity);
    }
}
