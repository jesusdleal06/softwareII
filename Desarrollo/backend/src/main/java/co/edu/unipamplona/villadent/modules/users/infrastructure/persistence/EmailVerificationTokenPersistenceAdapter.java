package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationTokenRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class EmailVerificationTokenPersistenceAdapter implements EmailVerificationTokenRepository {

    private final EmailVerificationTokenJpaRepository tokens;
    private final EmailVerificationTokenPersistenceMapper mapper;
    private final JdbcTemplate platformJdbc;

    public EmailVerificationTokenPersistenceAdapter(
            EmailVerificationTokenJpaRepository tokens,
            EmailVerificationTokenPersistenceMapper mapper,
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.tokens = tokens;
        this.mapper = mapper;
        this.platformJdbc = platformJdbc;
    }

    @Override
    public EmailVerificationToken save(EmailVerificationToken token) {
        EmailVerificationTokenJpaEntity entity = token.id() == null
                ? new EmailVerificationTokenJpaEntity()
                : tokens.findById(token.id()).orElseGet(EmailVerificationTokenJpaEntity::new);
        mapper.updateEntity(token, entity);
        return mapper.toDomain(tokens.save(entity));
    }

    @Override
    public Optional<EmailVerificationToken.Reference> consume(String tokenHash, Instant now) {
        // Platform pool: the confirmation link arrives with no clinic in the request, so the
        // tenant filter and row level security cannot scope this lookup. The conditional
        // update is the single-use rule; the clinic comes from the row it just consumed.
        Timestamp moment = Timestamp.from(now);
        int marked = platformJdbc.update("""
                update tokens_verificacion_correo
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
                  from tokens_verificacion_correo
                 where hash_token = ?
                """,
                (row, rowNumber) -> new EmailVerificationToken.Reference(
                        row.getLong("id_usuario"), row.getLong("id_clinica")),
                tokenHash).stream().findFirst();
    }
}
