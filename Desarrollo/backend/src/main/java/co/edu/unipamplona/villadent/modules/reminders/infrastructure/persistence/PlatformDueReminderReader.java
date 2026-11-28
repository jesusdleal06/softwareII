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
                SELECT DISTINCT id_clinica
                  FROM recordatorios
                 WHERE estado_envio = 'PROGRAMADO'
                   AND programado_para <= ?
                """, Long.class, Timestamp.from(now));
    }
}
