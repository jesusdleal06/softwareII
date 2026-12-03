package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.WhatsAppSignupException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppSignupConnection;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppSignupIntent;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
public class WhatsAppSignupJdbcAdapter implements WhatsAppSignupRepository {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public WhatsAppSignupJdbcAdapter(
            @Qualifier("platformJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("platformDataSource") DataSource platformDataSource) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(platformDataSource));
    }

    @Override
    public UUID createIntent(WhatsAppSignupIntent intent) {
        jdbc.update("""
                insert into intenciones_embedded_signup
                    (id, state_hash, id_clinica, id_usuario, creado_en, expira_en, usado_en)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                intent.id(), intent.stateHash(), intent.clinicId(), intent.userId(),
                timestamp(intent.createdAt()), timestamp(intent.expiresAt()), timestamp(intent.usedAt()));
        return intent.id();
    }

    @Override
    public Optional<WhatsAppSignupIntent> findIntent(UUID id) {
        List<WhatsAppSignupIntent> rows = jdbc.query("""
                select id, state_hash, id_clinica, id_usuario, creado_en, expira_en, usado_en
                  from intenciones_embedded_signup
                 where id = ?
                """, (rs, rowNum) -> new WhatsAppSignupIntent(
                rs.getObject("id", UUID.class),
                rs.getLong("id_clinica"),
                rs.getLong("id_usuario"),
                rs.getBytes("state_hash"),
                instant(rs, "creado_en"),
                instant(rs, "expira_en"),
                instant(rs, "usado_en")), id);
        return rows.stream().findFirst();
    }

    @Override
    public int countIntents(long clinicId, long userId, Instant since) {
        Integer count = jdbc.queryForObject("""
                select count(*) from intenciones_embedded_signup
                 where id_clinica = ? and id_usuario = ? and creado_en >= ?
                """, Integer.class, clinicId, userId, timestamp(since));
        return count == null ? 0 : count;
    }

    @Override
    public Optional<WhatsAppSignupConnection> findConnection(long clinicId) {
        List<WhatsAppSignupConnection> rows = jdbc.query("""
                select id_clinica, phone_number_id, numero_negocio, waba_id, token_cifrado, pin_cifrado,
                       origen, estado_conexion, plantilla_recordatorio, plantilla_confirmacion,
                       plantilla_verificacion, idioma_plantilla, conectado_en, desconectado_en,
                       motivo_desconexion, creado_en
                  from credenciales_whatsapp
                 where id_clinica = ?
                """, (rs, rowNum) -> connection(rs), clinicId);
        return rows.stream().findFirst();
    }

    @Override
    public boolean phoneNumberInUse(String phoneNumberId, long exceptClinicId) {
        Integer count = jdbc.queryForObject("""
                select count(*) from credenciales_whatsapp
                 where phone_number_id = ? and id_clinica <> ?
                """, Integer.class, phoneNumberId, exceptClinicId);
        return count != null && count > 0;
    }

    @Override
    public boolean wabaInUse(String wabaId, long exceptClinicId) {
        Integer count = jdbc.queryForObject("""
                select count(*) from credenciales_whatsapp
                 where waba_id = ? and id_clinica <> ?
                """, Integer.class, wabaId, exceptClinicId);
        return count != null && count > 0;
    }

    @Override
    public void completeIntent(UUID intentId, Instant usedAt, WhatsAppSignupConnection connection, long updatedBy) {
        transactions.executeWithoutResult(status -> {
            int markedUsed = jdbc.update("""
                    update intenciones_embedded_signup
                       set usado_en = ?
                     where id = ? and usado_en is null
                    """, timestamp(usedAt), intentId);
            if (markedUsed == 0) {
                // Another completion won the race: the intent was already consumed.
                throw new WhatsAppSignupException(
                        "EMBEDDED_SIGNUP_INTENT_USED",
                        "Esta conexión ya se completó. Actualiza la página para ver el estado.",
                        409);
            }
            jdbc.update("""
                    insert into credenciales_whatsapp
                        (id_clinica, phone_number_id, numero_negocio, token_cifrado, pin_cifrado, waba_id,
                         origen, estado_conexion, conectado_en, desconectado_en, motivo_desconexion,
                         plantilla_recordatorio, plantilla_confirmacion, plantilla_verificacion,
                         idioma_plantilla, activo, creado_por, actualizado_por, actualizado_en)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, true, ?, ?, ?)
                    on conflict (id_clinica) do update set
                        phone_number_id = excluded.phone_number_id,
                        numero_negocio = excluded.numero_negocio,
                        token_cifrado = excluded.token_cifrado,
                        pin_cifrado = excluded.pin_cifrado,
                        waba_id = excluded.waba_id,
                        origen = excluded.origen,
                        estado_conexion = excluded.estado_conexion,
                        conectado_en = excluded.conectado_en,
                        desconectado_en = null,
                        motivo_desconexion = null,
                        plantilla_recordatorio = excluded.plantilla_recordatorio,
                        plantilla_confirmacion = excluded.plantilla_confirmacion,
                        plantilla_verificacion = excluded.plantilla_verificacion,
                        idioma_plantilla = excluded.idioma_plantilla,
                        activo = true,
                        creado_por = coalesce(credenciales_whatsapp.creado_por, excluded.creado_por),
                        actualizado_por = excluded.actualizado_por,
                        actualizado_en = excluded.actualizado_en
                    """,
                    connection.clinicId(), connection.phoneNumberId(), connection.businessNumber(),
                    connection.encryptedToken(), connection.encryptedPin(), connection.wabaId(),
                    connection.origin(), connection.state(), timestamp(connection.connectedAt()),
                    timestamp(connection.disconnectedAt()), connection.disconnectionReason(),
                    connection.reminderTemplate(), connection.confirmationTemplate(),
                    connection.verificationTemplate(), connection.templateLanguage(),
                    updatedBy, updatedBy, timestamp(usedAt));
        });
    }

    @Override
    public void updateTemplates(long clinicId, String reminderTemplate, String confirmationTemplate,
            String verificationTemplate, String templateLanguage, String state, long updatedBy) {
        jdbc.update("""
                update credenciales_whatsapp
                   set plantilla_recordatorio = ?,
                       plantilla_confirmacion = ?,
                       plantilla_verificacion = ?,
                       idioma_plantilla = ?,
                       estado_conexion = ?,
                       actualizado_por = ?,
                       actualizado_en = now()
                 where id_clinica = ?
                """, reminderTemplate, confirmationTemplate, verificationTemplate, templateLanguage,
                state, updatedBy, clinicId);
    }

    @Override
    public Optional<Long> findClinicIdByWabaId(String wabaId) {
        List<Long> ids = jdbc.query("""
                select id_clinica from credenciales_whatsapp where waba_id = ?
                """, (rs, rowNum) -> rs.getLong("id_clinica"), wabaId);
        return ids.stream().findFirst();
    }

    @Override
    public void recordAccountState(long clinicId, String state, String reason, Instant now, Long updatedBy) {
        jdbc.update("""
                update credenciales_whatsapp
                   set estado_conexion = ?,
                       motivo_desconexion = ?,
                       desconectado_en = case when ? = 'desconectado' then ? else desconectado_en end,
                       actualizado_por = ?,
                       actualizado_en = ?
                 where id_clinica = ?
                """, state, reason, state, timestamp(now), updatedBy, timestamp(now), clinicId);
    }

    private static WhatsAppSignupConnection connection(ResultSet rs) throws SQLException {
        return new WhatsAppSignupConnection(
                rs.getLong("id_clinica"),
                rs.getString("phone_number_id"),
                rs.getString("numero_negocio"),
                rs.getString("waba_id"),
                rs.getBytes("token_cifrado"),
                rs.getBytes("pin_cifrado"),
                rs.getString("origen"),
                rs.getString("estado_conexion"),
                rs.getString("plantilla_recordatorio"),
                rs.getString("plantilla_confirmacion"),
                rs.getString("plantilla_verificacion"),
                rs.getString("idioma_plantilla"),
                instant(rs, "conectado_en"),
                instant(rs, "desconectado_en"),
                rs.getString("motivo_desconexion"),
                instant(rs, "creado_en"));
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
