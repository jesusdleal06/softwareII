package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.MfaStore;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PlatformMfaReset;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The second factor state of one account, written with plain SQL because three of its
 * operations are only safe when the database decides them:
 *
 * <ul>
 *   <li>claiming a TOTP step is one conditional update, so two simultaneous requests
 *       with the same code accept it once,</li>
 *   <li>consuming a recovery code is one conditional update, with the same effect,</li>
 *   <li>and replacing the codes marks the previous ones as used instead of deleting
 *       them (section 7: nothing is physically deleted).</li>
 * </ul>
 *
 * <p>Two pools, one row: an account of a clinic goes through the application pool, which
 * row level security filters, and a platform account (no clinic) through the platform
 * pool, exactly like {@code PlatformUserJdbcAdapter}. The clinic is always part of the
 * {@code where} clause as well, so the statement is right even when row level security
 * is not the one deciding.
 */
@Repository
public class MfaJdbcAdapter implements MfaStore, PlatformMfaReset {

    private static final String CLINIC_FILTER = "id_clinica = ?";
    private static final String PLATFORM_FILTER = "id_clinica is null";

    private final JdbcTemplate clinicJdbc;
    private final JdbcTemplate platformJdbc;

    public MfaJdbcAdapter(
            JdbcTemplate clinicJdbc, @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.clinicJdbc = clinicJdbc;
        this.platformJdbc = platformJdbc;
    }

    @Override
    public void stageSecret(Long clinicId, Long userId, byte[] encryptedSecret) {
        String sql = """
                UPDATE usuarios
                   SET totp_secret_cifrado = ?, totp_activado_en = NULL, totp_ultimo_paso = NULL,
                       actualizado_en = now()
                 WHERE id_usuario = ? AND %s
                """.formatted(filter(clinicId));
        int rows = clinicId == null
                ? jdbcFor(clinicId).update(sql, encryptedSecret, userId)
                : jdbcFor(clinicId).update(sql, encryptedSecret, userId, clinicId);
        requireOneRow(rows, "guardar el secreto del segundo factor");
    }

    @Override
    public void activate(Long clinicId, Long userId, Instant activatedAt) {
        String sql = """
                UPDATE usuarios
                   SET totp_activado_en = ?, actualizado_en = now()
                 WHERE id_usuario = ? AND %s
                """.formatted(filter(clinicId));
        int rows = clinicId == null
                ? jdbcFor(clinicId).update(sql, timestamp(activatedAt), userId)
                : jdbcFor(clinicId).update(sql, timestamp(activatedAt), userId, clinicId);
        requireOneRow(rows, "activar el segundo factor");
    }

    @Override
    public boolean claimStep(Long clinicId, Long userId, long step) {
        String sql = """
                UPDATE usuarios
                   SET totp_ultimo_paso = ?, actualizado_en = now()
                 WHERE id_usuario = ?
                   AND (totp_ultimo_paso IS NULL OR totp_ultimo_paso < ?)
                   AND %s
                """.formatted(filter(clinicId));
        int rows = clinicId == null
                ? jdbcFor(clinicId).update(sql, step, userId, step)
                : jdbcFor(clinicId).update(sql, step, userId, step, clinicId);
        return rows == 1;
    }

    @Override
    public void saveRecoveryCodes(Long clinicId, Long userId, List<String> codeHashes, Instant issuedAt) {
        invalidateRecoveryCodes(jdbcFor(clinicId), clinicId, userId, issuedAt);
        String sql = """
                INSERT INTO codigos_recuperacion_mfa (id_usuario, id_clinica, hash_codigo, creado_en)
                VALUES (?, ?, ?, ?)
                """;
        JdbcTemplate jdbc = jdbcFor(clinicId);
        for (String hash : codeHashes) {
            jdbc.update(sql, userId, clinicId, hash, timestamp(issuedAt));
        }
    }

    @Override
    public boolean consumeRecoveryCode(Long clinicId, Long userId, String codeHash, Instant usedAt) {
        String sql = """
                UPDATE codigos_recuperacion_mfa
                   SET usado_en = ?
                 WHERE id_usuario = ? AND hash_codigo = ? AND usado_en IS NULL AND %s
                """.formatted(filter(clinicId));
        int rows = clinicId == null
                ? jdbcFor(clinicId).update(sql, timestamp(usedAt), userId, codeHash)
                : jdbcFor(clinicId).update(sql, timestamp(usedAt), userId, codeHash, clinicId);
        return rows == 1;
    }

    @Override
    public void reset(Long clinicId, Long userId) {
        resetWith(jdbcFor(clinicId), clinicId, userId);
    }

    /**
     * The platform path acts outside the tenant of its session, so the row of the named
     * clinic is reached through the platform pool; the clinic is an argument and the row
     * must exist there, which is what makes a wrong clinic answer 404.
     */
    @Override
    public void resetInClinic(Long clinicId, Long userId) {
        Long found = platformJdbc.queryForList(
                        "SELECT id_usuario FROM usuarios WHERE id_usuario = ? AND id_clinica = ?",
                        Long.class, userId, clinicId)
                .stream().findFirst()
                .orElseThrow(() -> new NotFoundException("No se encontró el usuario."));
        resetWith(platformJdbc, clinicId, found);
    }

    private void resetWith(JdbcTemplate jdbc, Long clinicId, Long userId) {
        String sql = """
                UPDATE usuarios
                   SET totp_secret_cifrado = NULL, totp_activado_en = NULL, totp_ultimo_paso = NULL,
                       actualizado_en = now()
                 WHERE id_usuario = ? AND %s
                """.formatted(filter(clinicId));
        int rows = clinicId == null
                ? jdbc.update(sql, userId)
                : jdbc.update(sql, userId, clinicId);
        requireOneRow(rows, "borrar el segundo factor");
        invalidateRecoveryCodes(jdbc, clinicId, userId, Instant.now());
    }

    private void invalidateRecoveryCodes(
            JdbcTemplate jdbc, Long clinicId, Long userId, Instant moment) {
        String sql = """
                UPDATE codigos_recuperacion_mfa
                   SET usado_en = ?
                 WHERE id_usuario = ? AND usado_en IS NULL AND %s
                """.formatted(filter(clinicId));
        if (clinicId == null) {
            jdbc.update(sql, timestamp(moment), userId);
        } else {
            jdbc.update(sql, timestamp(moment), userId, clinicId);
        }
    }

    private JdbcTemplate jdbcFor(Long clinicId) {
        return clinicId == null ? platformJdbc : clinicJdbc;
    }

    private static String filter(Long clinicId) {
        return clinicId == null ? PLATFORM_FILTER : CLINIC_FILTER;
    }

    private static void requireOneRow(int rows, String action) {
        if (rows != 1) {
            throw new IllegalStateException("No se pudo " + action + " de la cuenta indicada.");
        }
    }

    private static java.sql.Timestamp timestamp(Instant instant) {
        return instant == null ? null : java.sql.Timestamp.from(instant);
    }
}
