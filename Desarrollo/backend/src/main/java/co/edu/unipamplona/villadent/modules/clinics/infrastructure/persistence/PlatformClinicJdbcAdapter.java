package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.PlatformClinicRepository;
import co.edu.unipamplona.villadent.shared.error.ConflictException;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * Platform administration over the platform pool, which bypasses row level
 * security. Every write runs inside one transaction of that pool, so a clinic is
 * never left half provisioned.
 */
@Repository
public class PlatformClinicJdbcAdapter implements PlatformClinicRepository {

    private static final String SELECT_CLINIC = """
            select id_clinica, slug, nombre, nombre_corto, direccion, telefono,
                   whatsapp, zona_horaria, codigo_pais, activa
              from clinicas
            """;

    private static final RowMapper<Clinic> CLINIC_ROW = (row, number) -> new Clinic(
            row.getLong(1),
            new co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug(row.getString(2)),
            row.getString(3),
            row.getString(4),
            row.getString(5),
            row.getString(6),
            row.getString(7),
            row.getString(8),
            row.getString(9),
            row.getBoolean(10));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public PlatformClinicJdbcAdapter(
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc,
            @Qualifier("platformDataSource") DataSource platformDataSource) {
        this.jdbc = platformJdbc;
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(platformDataSource));
    }

    @Override
    public List<Clinic> findAll() {
        return jdbc.query(SELECT_CLINIC + " order by id_clinica", CLINIC_ROW);
    }

    @Override
    public Optional<Clinic> findById(long clinicId) {
        return jdbc.query(SELECT_CLINIC + " where id_clinica = ?", CLINIC_ROW, clinicId)
                .stream()
                .findFirst();
    }

    @Override
    public boolean existsBySlug(String slug) {
        Long total = jdbc.queryForObject(
                "select count(*) from clinicas where slug = ?", Long.class, slug);
        return total != null && total > 0;
    }

    @Override
    public Optional<String> findVerifiedDomain(long clinicId) {
        return jdbc.queryForList("""
                select dominio from dominios_clinica
                 where id_clinica = ? and verificado
                 order by dominio
                 limit 1
                """, String.class, clinicId).stream().findFirst();
    }

    @Override
    public Optional<Long> findDomainOwner(String domain) {
        return jdbc.queryForList(
                "select id_clinica from dominios_clinica where lower(dominio) = lower(?)",
                Long.class, domain).stream().findFirst();
    }

    @Override
    public boolean phoneNumberIdInUse(String phoneNumberId, long exceptClinicId) {
        Long total = jdbc.queryForObject("""
                select count(*) from credenciales_whatsapp
                 where phone_number_id = ? and id_clinica <> ?
                """, Long.class, phoneNumberId, exceptClinicId);
        return total != null && total > 0;
    }

    @Override
    public Clinic provision(NewClinic clinic) {
        try {
            return transactions.execute(status -> insert(clinic));
        } catch (DuplicateKeyException duplicate) {
            throw new ConflictException(
                    "CLINIC_CONFLICT", "Ya existe una clínica o un usuario con esos datos.");
        }
    }

    private Clinic insert(NewClinic clinic) {
        Long clinicId = jdbc.queryForObject("""
                insert into clinicas
                    (slug, nombre, nombre_corto, zona_horaria, codigo_pais, prefijo_cita,
                     creado_por, whatsapp)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                returning id_clinica
                """, Long.class,
                clinic.slug(), clinic.name(), clinic.shortName(), clinic.timeZone(),
                clinic.countryCode(), clinic.appointmentPrefix(), clinic.createdBy(), null);

        jdbc.update("""
                insert into configuracion_clinica
                    (id_clinica, recordatorio_dia_antes, recordatorio_mismo_dia)
                values (?, ?, ?)
                """, clinicId, clinic.reminderTimes().dayBefore(), clinic.reminderTimes().sameDay());

        for (ClinicDaySchedule day : clinic.schedule().days()) {
            for (ClinicShift shift : day.shifts()) {
                jdbc.update("""
                        insert into horarios_clinica
                            (id_clinica, dia_semana, nombre_turno, hora_inicio, hora_fin, activo)
                        values (?, ?, ?, ?, ?, true)
                        """, clinicId, day.dayOfWeek(), shift.name(), shift.start(), shift.end());
            }
        }

        jdbc.update("""
                insert into usuarios (nombre, correo, password_hash, id_rol, activo, id_clinica)
                values (?, ?, ?, (select id_rol from roles where nombre_rol = 'AUXILIAR'), true, ?)
                """, clinic.firstAssistant().name(), clinic.firstAssistant().email(),
                clinic.firstAssistant().passwordHash(), clinicId);

        return new Clinic(clinicId,
                new co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug(clinic.slug()),
                clinic.name(), clinic.shortName(), null, null, null,
                clinic.timeZone(), clinic.countryCode(), true);
    }

    @Override
    public void setActive(long clinicId, boolean active) {
        jdbc.update("update clinicas set activa = ? where id_clinica = ?", active, clinicId);
    }

    @Override
    public void setCustomDomain(long clinicId, String domain) {
        transactions.executeWithoutResult(status -> {
            jdbc.update("update dominios_clinica set verificado = false where id_clinica = ?", clinicId);
            jdbc.update("""
                    insert into dominios_clinica (dominio, id_clinica, verificado)
                    values (?, ?, true)
                    on conflict (dominio) do update
                        set verificado = true
                        where dominios_clinica.id_clinica = excluded.id_clinica
                    """, domain, clinicId);
        });
    }

    @Override
    public void saveCredentials(long clinicId, WhatsAppCredentials credentials, Long createdBy) {
        transactions.executeWithoutResult(status -> jdbc.update("""
                insert into credenciales_whatsapp
                    (id_clinica, phone_number_id, numero_negocio, token_cifrado,
                     plantilla_recordatorio, plantilla_verificacion, idioma_plantilla, activo, creado_por)
                values (?, ?, ?, ?, ?, ?, ?, true, ?)
                on conflict (id_clinica) do update set
                    phone_number_id = excluded.phone_number_id,
                    numero_negocio = excluded.numero_negocio,
                    token_cifrado = excluded.token_cifrado,
                    plantilla_recordatorio = excluded.plantilla_recordatorio,
                    plantilla_verificacion = excluded.plantilla_verificacion,
                    idioma_plantilla = excluded.idioma_plantilla,
                    activo = true,
                    creado_por = coalesce(credenciales_whatsapp.creado_por, excluded.creado_por)
                """, clinicId, credentials.phoneNumberId(), credentials.businessNumber(),
                credentials.encryptedToken(), credentials.reminderTemplate(),
                credentials.verificationTemplate(), credentials.language(), createdBy));
    }
}
