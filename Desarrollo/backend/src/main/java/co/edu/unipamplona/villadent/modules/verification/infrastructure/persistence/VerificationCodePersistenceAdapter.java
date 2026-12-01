package co.edu.unipamplona.villadent.modules.verification.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.verification.domain.model.PhoneVerificationCode;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VerificationCodePersistenceAdapter implements VerificationCodeRepository {

    /** Global per-IP limit (spec section 8.6) needs the pool that bypasses RLS. */
    private static final String COUNT_BY_CLIENT_IP = """
            select count(*) from codigos_verificacion
             where ip_cliente = ?
               and creado_en >= ?
            """;

    private final VerificationCodeJpaRepository codes;
    private final VerificationCodePersistenceMapper mapper;
    private final JdbcTemplate platformJdbc;

    public VerificationCodePersistenceAdapter(
            VerificationCodeJpaRepository codes,
            VerificationCodePersistenceMapper mapper,
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.codes = codes;
        this.mapper = mapper;
        this.platformJdbc = platformJdbc;
    }

    @Override
    public PhoneVerificationCode save(PhoneVerificationCode code) {
        VerificationCodeJpaEntity entity = code.id() == null
                ? new VerificationCodeJpaEntity()
                : codes.findById(code.id()).orElseGet(VerificationCodeJpaEntity::new);
        mapper.updateEntity(code, entity);
        return mapper.toDomain(codes.save(entity));
    }

    @Override
    public Optional<PhoneVerificationCode> findLatestByPhone(String phone) {
        return codes.findFirstByPhoneOrderByIdDesc(phone).map(mapper::toDomain);
    }

    @Override
    public Optional<PhoneVerificationCode> findByVerificationIdHash(String verificationIdHash) {
        return codes.findFirstByVerificationIdHash(verificationIdHash).map(mapper::toDomain);
    }

    @Override
    public long countByPhoneSince(String phone, Instant since) {
        return codes.countByPhoneAndCreatedAtGreaterThanEqual(phone, since);
    }

    @Override
    public long countByClientIpSince(String clientIp, Instant since) {
        // Global across clinics on purpose (spec section 8.6): a clinic-scoped
        // count would let every clinic reuse the same hourly budget.
        Long total = platformJdbc.queryForObject(
                COUNT_BY_CLIENT_IP, Long.class, clientIp, Timestamp.from(since));
        return total == null ? 0L : total;
    }

    @Override
    public void invalidateActiveByPhone(String phone) {
        codes.invalidateActiveByPhone(phone);
    }

    @Override
    public Optional<PhoneVerificationCode> registerWrongAttempt(Long id, Instant now) {
        int updated = codes.incrementAttempts(id, PhoneVerificationCode.MAX_ATTEMPTS, now);
        if (updated == 0) {
            return Optional.empty();
        }
        return codes.findById(id).map(mapper::toDomain);
    }

    @Override
    public boolean markVerifiedIfPending(Long id, Instant now) {
        return codes.markVerifiedIfPending(id, now) > 0;
    }

    @Override
    public boolean markConsumedIfVerified(String verificationIdHash, Instant now) {
        return codes.markConsumedIfVerified(verificationIdHash, now) > 0;
    }

    @Override
    public void lockPhoneRequests(String phone) {
        codes.acquireTransactionLock("phone:" + phone);
    }

    @Override
    public void lockClientIpRequests(String clientIp) {
        codes.acquireTransactionLock("ip:" + clientIp);
    }
}
