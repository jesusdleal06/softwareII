package co.edu.unipamplona.villadent.modules.reminders.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.DueReminderReader;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The poll is cross-clinic, so it runs on the platform pool: that role bypasses row
 * level security and only the clinic ids leave this query, never a row of theirs.
 */
@Component
public class PlatformDueReminderReader implements DueReminderReader {

    private final JdbcTemplate platformJdbc;

    public PlatformDueReminderReader(@Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.platformJdbc = platformJdbc;
    }

    @Override
    public List<Long> findDueClinicIds(Instant now) {
        return platformJdbc.queryForList("""
                SELECT DISTINCT r.id_clinica
                  FROM recordatorios r
                  JOIN clinicas c ON c.id_clinica = r.id_clinica
                 WHERE r.estado_envio = 'PROGRAMADO'
                   AND r.programado_para <= ?
                   AND c.activa = TRUE
                """, Long.class, Timestamp.from(now));
    }
}
