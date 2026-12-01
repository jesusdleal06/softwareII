package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationTokenRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class EmailVerificationTokenPersistenceAdapter implements EmailVerificationTokenRepository {

    private final EmailVerificationTokenJpaRepository tokens;
    private final EmailVerificationTokenPersistenceMapper mapper;

    public EmailVerificationTokenPersistenceAdapter(
            EmailVerificationTokenJpaRepository tokens,
            EmailVerificationTokenPersistenceMapper mapper) {
        this.tokens = tokens;
        this.mapper = mapper;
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
    public Optional<Long> consume(String tokenHash, Instant now) {
        if (tokens.markUsed(tokenHash, now) == 0) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(tokenHash).map(EmailVerificationTokenJpaEntity::getUserId);
    }
}
