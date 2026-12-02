package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordResetToken;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetTokenRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PasswordResetTokenPersistenceAdapter implements PasswordResetTokenRepository {

    private final PasswordResetTokenJpaRepository tokens;
    private final PasswordResetTokenPersistenceMapper mapper;
    private final JdbcTemplate platformJdbc;

    public PasswordResetTokenPersistenceAdapter(
            PasswordResetTokenJpaRepository tokens,
            PasswordResetTokenPersistenceMapper mapper,
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.tokens = tokens;
        this.mapper = mapper;
        this.platformJdbc = platformJdbc;
    }

    @Override
    public PasswordResetToken save(PasswordResetToken token) {
        PasswordResetTokenJpaEntity entity = token.id() == null
                ? new PasswordResetTokenJpaEntity()
                : tokens.findById(token.id()).orElseGet(PasswordResetTokenJpaEntity::new);
        mapper.updateEntity(token, entity);
        return mapper.toDomain(tokens.save(entity));
    }

    @Override
    public Optional<PasswordResetToken.Reference> consume(String tokenHash, Instant now) {
        // Platform pool: the reset link arrives with no guaranteed clinic in the request,
        // so neither the tenant filter nor row level security can scope this lookup. The
        // conditional update is the single-use rule; the clinic comes from the row.
        Timestamp moment = Timestamp.from(now);
        int marked = platformJdbc.update("""
                update tokens_restablecimiento_password
                   set usado_en = ?
                 where hash_token = ?
                   and usado_en is null
                   and expira_en > ?
                """, moment, tokenHash, moment);
        if (marked == 0) {
            return Optional.empty();
        }
        return platformJdbc.query("""
                select id_usuario, id_clinica
                  from tokens_restablecimiento_password
                 where hash_token = ?
                """,
                (row, rowNumber) -> new PasswordResetToken.Reference(
                        row.getLong("id_usuario"), row.getLong("id_clinica")),
                tokenHash).stream().findFirst();
    }

    @Override
    public long countCreatedSince(Long clinicId, Long userId, Instant since) {
        Long total = platformJdbc.queryForObject("""
                select count(*)
                  from tokens_restablecimiento_password
                 where id_clinica = ?
                   and id_usuario = ?
                   and creado_en > ?
                """, Long.class, clinicId, userId, Timestamp.from(since));
        return total == null ? 0 : total;
    }

    @Override
    public void invalidateActive(Long clinicId, Long userId, Instant now) {
        platformJdbc.update("""
                update tokens_restablecimiento_password
                   set usado_en = ?
                 where id_clinica = ?
                   and id_usuario = ?
                   and usado_en is null
                """, Timestamp.from(now), clinicId, userId);
    }
}
