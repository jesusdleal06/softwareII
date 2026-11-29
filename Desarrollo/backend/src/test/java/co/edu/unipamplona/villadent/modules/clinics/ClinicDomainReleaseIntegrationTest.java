package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CP-RF14-20 and S3: only the platform administration releases a custom domain, a
 * replacement alone keeps the ownership of the replaced domain, and a released domain
 * needs a fresh verification before another clinic serves traffic with it. Every claim
 * is kept as its own row, so releasing never deletes the history.
 *
 * <p>Claiming and releasing the same domain both read its claim history before writing
 * it, so they take one transaction-scoped platform lock per normalized domain
 * ({@link #DOMAIN_LOCK_SQL}, derived by {@code PlatformClinicJdbcAdapter}). The
 * serialization checks below are positive: they assert that same-domain work queues
 * behind the platform transaction, that unrelated domains keep flowing, and that two
 * interleaved operations still leave one coherent claim.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class ClinicDomainReleaseIntegrationTest {

    private static final String CLINIC_A = "dominio-a";
    private static final String CLINIC_B = "dominio-b";
    private static final String DOMAIN = "citas.villadent.com";
    private static final String REPLACEMENT = "agenda.villadent.com";
    private static final String PASSWORD = "clave-segura";

    /**
     * The per-domain platform lock the claim and release paths acquire, keyed by the
     * normalized domain so {@code Citas.Villadent.com.} and {@code citas.villadent.com}
     * share one lock. It mirrors {@code PlatformClinicJdbcAdapter.DOMAIN_LOCK}.
     */
    private static final String DOMAIN_LOCK_SQL =
            "select pg_advisory_xact_lock("
                    + "hashtext('dominio_clinica:' || lower(rtrim(btrim(coalesce(?::text, ''), '.')))))";

    /**
     * The per-clinic platform lock of the domain registry, taken by both registry
     * mutations before the per-domain lock. It mirrors
     * {@code PlatformClinicJdbcAdapter.CLINIC_REGISTRY_LOCK}.
     */
    private static final String CLINIC_REGISTRY_LOCK_SQL =
            "select pg_advisory_xact_lock(hashtext('clinica_dominios:' || ?::text))";

    private static final long BLOCKED_WAIT_SECONDS = 3;
    private static final long COMPLETION_WAIT_SECONDS = 30;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate db;

    /** The platform pool, the one the claim and release transactions run on. */
    @Autowired
    @Qualifier("platformDataSource")
    private DataSource platformDataSource;

    private String platformToken;
    private long platformUserId;
    private String assistantToken;
    private String dentistToken;

    @BeforeEach
    void setUp() throws Exception {
        platformToken = platformLogin();
        TenantTestSupport.createClinic(db, CLINIC_A, "Clínica Dominio A", true);
        TenantTestSupport.createClinic(db, CLINIC_B, "Clínica Dominio B", true);
        String assistantEmail = TenantTestSupport.uniqueEmail("auxiliar");
        TenantTestSupport.createUser(db, clinicId(CLINIC_A), "Auxiliar de A", assistantEmail,
                passwordHasher.hash(PASSWORD), "AUXILIAR");
        assistantToken = TenantTestSupport.login(mockMvc, CLINIC_A, assistantEmail, PASSWORD);
        String dentistEmail = TenantTestSupport.uniqueEmail("odontologo");
        TenantTestSupport.createUser(db, clinicId(CLINIC_A), "Odontólogo de A", dentistEmail,
                passwordHasher.hash(PASSWORD), "ODONTOLOGO");
        dentistToken = TenantTestSupport.login(mockMvc, CLINIC_A, dentistEmail, PASSWORD);
    }

    @Test
    @DisplayName("CP-RF14-20: only the platform administration releases a domain and a released domain needs fresh verification")
    void onlyThePlatformAdministrationReleasesADomain() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        long clinicB = clinicId(CLINIC_B);
        registerDomain(clinicA, DOMAIN);
        assertThat(claim(DOMAIN).clinicId()).isEqualTo(clinicA);
        assertThat(claim(DOMAIN).verified()).isTrue();

        // 1) The auxiliary and the dentist of A cannot release it, and neither can an
        //    anonymous caller: the domain stays verified and assigned to A.
        mockMvc.perform(release(clinicA, DOMAIN).header(
                        HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(assistantToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(release(clinicA, DOMAIN).header(
                        HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(dentistToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(release(clinicA, DOMAIN))
                .andExpect(status().isUnauthorized());
        assertThat(claim(DOMAIN).clinicId()).isEqualTo(clinicA);
        assertThat(claim(DOMAIN).verified()).isTrue();
        assertThat(claim(DOMAIN).releasedAt()).isNull();

        // 2) Replacing A's domain only unverifies the old one: it stays owned by A, so
        //    B cannot claim it yet.
        mockMvc.perform(patchDomain(clinicA, REPLACEMENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customDomain").value(REPLACEMENT));
        mockMvc.perform(patchDomain(clinicB, DOMAIN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_DOMAIN_TAKEN"));
        assertThat(claim(DOMAIN).clinicId()).isEqualTo(clinicA);
        assertThat(claim(DOMAIN).verified()).isFalse();
        assertThat(claim(DOMAIN).releasedAt()).isNull();

        // 3) The platform releases the replaced domain; A's row is kept as history and
        //    B's new claim needs a fresh verification before it serves traffic.
        mockMvc.perform(release(clinicA, DOMAIN).header(
                        HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isOk());
        assertThat(claim(DOMAIN)).isNull();
        assertThat(history(DOMAIN)).hasSize(1);
        assertThat(history(DOMAIN).get(0).clinicId()).isEqualTo(clinicA);
        assertThat(history(DOMAIN).get(0).releasedAt()).isNotNull();
        assertThat(history(DOMAIN).get(0).releasedBy()).isNotNull();

        mockMvc.perform(patchDomain(clinicB, DOMAIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customDomain").value(DOMAIN));
        assertThat(registryRows(DOMAIN)).isEqualTo(2);
        assertThat(claim(DOMAIN).clinicId()).isEqualTo(clinicB);
        assertThat(claim(DOMAIN).verified()).isFalse();

        // A released host stays a known host: while B's claim is unverified the public
        // profile is not served, and it does not fall back to the default clinic.
        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, DOMAIN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"));

        // The fresh verification is a platform operation on B's own claim.
        db.update("""
                update dominios_clinica set verificado = true
                 where lower(dominio) = lower(?) and liberado_en is null
                """, DOMAIN);
        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, DOMAIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(CLINIC_B))
                .andExpect(jsonPath("$.name").value("Clínica Dominio B"));
    }

    @Test
    @DisplayName("S3: a released claim is frozen: it cannot be released twice or verified again")
    void aReleasedClaimCannotBeReusedByItsOldOwner() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        String domain = uniqueDomain();
        registerDomain(clinicA, domain);
        releaseDomain(clinicA, domain);

        mockMvc.perform(release(clinicA, domain).header(
                        HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_DOMAIN_NOT_HELD"));

        Long releasedId = db.queryForObject("""
                select id_dominio from dominios_clinica
                 where lower(dominio) = lower(?) and liberado_en is not null
                """, Long.class, domain);
        assertThatThrownBy(() -> db.update(
                        "update dominios_clinica set verificado = true where id_dominio = ?", releasedId))
                .isInstanceOf(DataAccessException.class);
        assertThat(history(domain)).hasSize(1);
        assertThat(history(domain).get(0).verified()).isFalse();
    }

    @Test
    @DisplayName("S3: a clinic cannot release a domain it does not hold")
    void aClinicCannotReleaseADomainItDoesNotHold() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        long clinicB = clinicId(CLINIC_B);
        String domain = uniqueDomain();
        registerDomain(clinicA, domain);

        mockMvc.perform(release(clinicB, domain).header(
                        HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_DOMAIN_NOT_HELD"));

        assertThat(claim(domain).clinicId()).isEqualTo(clinicA);
        assertThat(claim(domain).verified()).isTrue();
    }

    @Test
    @DisplayName("S3: a released domain has one current claim and the other clinics get a conflict")
    void aReleasedDomainHasOnlyOneCurrentClaim() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        long clinicB = clinicId(CLINIC_B);
        long clinicC = TenantTestSupport.createClinic(
                db, "dominio-c", "Clínica Dominio C", true);
        String domain = uniqueDomain();
        registerDomain(clinicA, domain);
        releaseDomain(clinicA, domain);

        registerDomain(clinicB, domain);
        mockMvc.perform(patchDomain(clinicC, domain))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_DOMAIN_TAKEN"));

        assertThat(claim(domain).clinicId()).isEqualTo(clinicB);
        assertThat(claim(domain).verified()).isFalse();
        assertThat(registryRows(domain)).isEqualTo(2);
    }

    @Test
    @DisplayName("S3: replacing a domain keeps the ownership and re-registering it keeps it verified")
    void replacementKeepsTheOwnershipOfTheReplacedDomain() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        String first = uniqueDomain();
        String second = uniqueDomain();

        registerDomain(clinicA, first);
        registerDomain(clinicA, second);
        assertThat(claim(first).clinicId()).isEqualTo(clinicA);
        assertThat(claim(first).verified()).isFalse();
        assertThat(claim(second).verified()).isTrue();

        registerDomain(clinicA, first);
        assertThat(claim(first).verified()).isTrue();
        assertThat(registryRows(first)).isEqualTo(1);
    }

    @Test
    @DisplayName("S3: an ordinary settings save keeps a reclaimed claim pending")
    void anOrdinarySettingsSaveKeepsAReclaimedClaimPending() throws Exception {
        long clinic = TenantTestSupport.createClinic(
                db, "dominio-d", "Clínica Dominio D", true);
        String domain = uniqueDomain();
        // Inert claim history: a released claim of the same clinic and its pending reclaim.
        insertReleasedClaim(clinic, domain);
        insertClaim(clinic, domain, false);

        // Saving the very same custom domain is an ordinary settings edit, not a
        // verification: the pending claim must stay pending.
        mockMvc.perform(patchDomain(clinic, domain))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customDomain").value(domain));

        assertThat(claim(domain).clinicId()).isEqualTo(clinic);
        assertThat(claim(domain).verified()).isFalse();
        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, domain))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"));
    }

    @Test
    @DisplayName("S3: an ordinary settings save does not revoke a verified reclaimed claim")
    void anOrdinarySettingsSaveKeepsAVerifiedReclaimedClaimVerified() throws Exception {
        long clinic = TenantTestSupport.createClinic(
                db, "dominio-e", "Clínica Dominio E", true);
        String domain = uniqueDomain();
        // Inert claim history: the clinic released the domain before and the reclaim was
        // already verified by the platform.
        insertReleasedClaim(clinic, domain);
        insertClaim(clinic, domain, true);

        mockMvc.perform(patchDomain(clinic, domain))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customDomain").value(domain));

        assertThat(claim(domain).verified()).isTrue();
        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, domain))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("dominio-e"));
    }

    @Test
    @DisplayName("S3: a release row records the release time and the platform user together")
    void aReleaseRowRecordsTimeAndActorTogether() throws Exception {
        long clinic = TenantTestSupport.createClinic(
                db, "dominio-f", "Clínica Dominio F", true);
        String domain = uniqueDomain();
        long claimId = insertClaim(clinic, domain, false);

        assertThatThrownBy(() -> db.update(
                        "update dominios_clinica set liberado_en = now() where id_dominio = ?",
                        claimId))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> db.update(
                        "update dominios_clinica set liberado_por = ? where id_dominio = ?",
                        platformUserId, claimId))
                .isInstanceOf(DataAccessException.class);

        assertThat(claim(domain).clinicId()).isEqualTo(clinic);
        assertThat(claim(domain).verified()).isFalse();
        assertThat(claim(domain).releasedAt()).isNull();
        assertThat(claim(domain).releasedBy()).isNull();
    }

    @Test
    @DisplayName("S3: claiming a domain nobody holds yet serializes on the per-domain platform lock")
    void aClaimSerializesOnThePerDomainPlatformLock() throws Exception {
        long clinicB = clinicId(CLINIC_B);
        String domain = uniqueDomain();
        String unrelated = uniqueDomain();

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (Connection holder = platformDataSource.getConnection()) {
            holder.setAutoCommit(false);
            // A domain with no claim at all: the lock is taken before the history lookup
            // that decides whether the claim starts verified.
            holdDomainLock(holder, domain);

            Future<MvcResult> pendingClaim = pool.submit(
                    () -> mockMvc.perform(patchDomain(clinicB, domain)).andReturn());

            // A different clinic and domain share neither registry lock.
            long unrelatedClinic = clinicId(CLINIC_A);
            mockMvc.perform(patchDomain(unrelatedClinic, unrelated))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customDomain").value(unrelated));
            assertThat(claim(unrelated).clinicId()).isEqualTo(unrelatedClinic);

            // The claim of the locked domain waits for the platform transaction...
            assertThat(claim(domain)).isNull();
            assertThatThrownBy(() -> pendingClaim.get(BLOCKED_WAIT_SECONDS, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);

            // ...and applies as soon as that transaction ends, verified at once because
            // nobody ever held the domain before, exactly as before this change.
            holder.rollback();
            assertThat(pendingClaim.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                    .getResponse().getStatus()).isEqualTo(200);
            assertThat(claim(domain).clinicId()).isEqualTo(clinicB);
            assertThat(claim(domain).verified()).isTrue();
            assertThat(registryRows(domain)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("S3: releasing a domain nobody holds takes the same per-domain platform lock")
    void aReleaseOfAnUnheldDomainSerializesOnThePerDomainPlatformLock() throws Exception {
        long clinicB = clinicId(CLINIC_B);
        String domain = uniqueDomain();

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (Connection holder = platformDataSource.getConnection()) {
            holder.setAutoCommit(false);
            // Neither a current claim nor history: the release still takes the lock
            // before it decides that the clinic holds nothing to release.
            holdDomainLock(holder, domain);

            Future<MvcResult> pendingRelease = pool.submit(
                    () -> mockMvc.perform(release(clinicB, domain)
                                    .header(HttpHeaders.AUTHORIZATION,
                                            TenantTestSupport.bearer(platformToken)))
                            .andReturn());

            assertThatThrownBy(() -> pendingRelease.get(BLOCKED_WAIT_SECONDS, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);

            holder.rollback();
            assertThat(pendingRelease.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                    .getResponse().getStatus()).isEqualTo(409);
            assertThat(registryRows(domain)).isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("S3: a release and an ordinary save of one domain serialize into a coherent claim")
    void aReleaseAndAnOrdinarySaveOfTheSameDomainSerialize() throws Exception {
        long clinic = TenantTestSupport.createClinic(
                db, "dominio-g", "Clínica Dominio G", true);
        int rounds = 3;

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < rounds; round++) {
                String domain = uniqueDomain();
                registerDomain(clinic, domain);
                CountDownLatch start = new CountDownLatch(1);

                Future<MvcResult> saved = pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(patchDomain(clinic, domain)).andReturn();
                });
                Future<MvcResult> released = pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(release(clinic, domain)
                                    .header(HttpHeaders.AUTHORIZATION,
                                            TenantTestSupport.bearer(platformToken)))
                            .andReturn();
                });
                start.countDown();

                // Both are ordinary platform operations of one domain: one queues behind
                // the other, so each answers its own defined status instead of failing on
                // the database constraints of a half-applied interleaving.
                assertThat(saved.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                        .getResponse().getStatus()).isEqualTo(200);
                assertThat(released.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                        .getResponse().getStatus()).isEqualTo(200);

                // Either the save landed before the release (nothing is held now) or
                // after it (a fresh, unverified claim); the released row is history in
                // both orders and the domain never serves traffic again unverified.
                assertThat(registryRows(domain)).isBetween(1, 2);
                assertThat(history(domain)).hasSize(1);
                assertThat(history(domain).get(0).clinicId()).isEqualTo(clinic);
                if (claim(domain) != null) {
                    assertThat(claim(domain).clinicId()).isEqualTo(clinic);
                    assertThat(claim(domain).verified()).isFalse();
                }
                mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, domain))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("clinic_not_found"));
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("S3: saving another domain of the same clinic waits for that clinic's registry lock")
    void anOrdinarySaveWaitsForTheClinicRegistryLock() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        long clinicB = clinicId(CLINIC_B);
        String held = uniqueDomain();
        String saved = uniqueDomain();
        String otherClinic = uniqueDomain();
        registerDomain(clinicA, held);

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (Connection holder = platformDataSource.getConnection()) {
            holder.setAutoCommit(false);
            // An ordinary save rewrites the sibling claims of the whole clinic, so the
            // clinic's registry is what serializes, even when the domain being saved is
            // not one of the rows that change.
            holdClinicRegistryLock(holder, clinicA);

            Future<MvcResult> pendingSave = pool.submit(
                    () -> mockMvc.perform(patchDomain(clinicA, saved)).andReturn());

            // Another clinic is another registry and keeps flowing.
            mockMvc.perform(patchDomain(clinicB, otherClinic))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customDomain").value(otherClinic));
            assertThat(claim(otherClinic).clinicId()).isEqualTo(clinicB);

            assertThat(claim(saved)).isNull();
            assertThatThrownBy(() -> pendingSave.get(BLOCKED_WAIT_SECONDS, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);

            holder.rollback();

            assertThat(pendingSave.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                    .getResponse().getStatus()).isEqualTo(200);
            assertThat(claim(saved).clinicId()).isEqualTo(clinicA);
            assertThat(claim(saved).verified()).isTrue();
            // The replaced domain keeps its owner and stops being verified, as before.
            assertThat(claim(held).clinicId()).isEqualTo(clinicA);
            assertThat(claim(held).verified()).isFalse();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("S3: two concurrent saves of different domains of one clinic leave one verified claim")
    void concurrentSavesOfDifferentDomainsOfOneClinicSerialize() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        int rounds = 3;

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < rounds; round++) {
                String first = uniqueDomain();
                String second = uniqueDomain();
                CountDownLatch start = new CountDownLatch(1);

                Future<MvcResult> savedFirst = pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(patchDomain(clinicA, first)).andReturn();
                });
                Future<MvcResult> savedSecond = pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(patchDomain(clinicA, second)).andReturn();
                });
                start.countDown();

                assertThat(savedFirst.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                        .getResponse().getStatus()).isEqualTo(200);
                assertThat(savedSecond.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                        .getResponse().getStatus()).isEqualTo(200);

                // Both claims are kept and the save that ran last serves traffic: a clinic
                // never ends with two verified claims, nor with none.
                assertThat(verifiedClaimsOf(clinicA)).hasSize(1);
                assertThat(verifiedClaimsOf(clinicA).get(0)).isIn(first, second);
                assertThat(currentClaimsOf(clinicA)).isGreaterThanOrEqualTo(2);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("S3: a release and a save of another domain of the same clinic serialize without a cycle")
    void aReleaseAndASaveOfAnotherDomainOfTheSameClinicSerialize() throws Exception {
        long clinicA = clinicId(CLINIC_A);
        String released = uniqueDomain();
        String saved = uniqueDomain();
        registerDomain(clinicA, released);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try (Connection holder = platformDataSource.getConnection()) {
            holder.setAutoCommit(false);
            holdClinicRegistryLock(holder, clinicA);

            CountDownLatch start = new CountDownLatch(1);
            Future<MvcResult> pendingRelease = pool.submit(() -> {
                start.await();
                return mockMvc.perform(release(clinicA, released)
                                .header(HttpHeaders.AUTHORIZATION,
                                        TenantTestSupport.bearer(platformToken)))
                        .andReturn();
            });
            Future<MvcResult> pendingSave = pool.submit(() -> {
                start.await();
                return mockMvc.perform(patchDomain(clinicA, saved)).andReturn();
            });
            start.countDown();

            // Both acquire the clinic registry first and the domain second, so neither can
            // wait for a lock the other holds while holding one of its own: both queue
            // behind the held transaction instead of deadlocking with each other.
            assertThatThrownBy(() -> pendingRelease.get(BLOCKED_WAIT_SECONDS, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);
            assertThatThrownBy(() -> pendingSave.get(BLOCKED_WAIT_SECONDS, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);

            holder.rollback();

            assertThat(pendingSave.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                    .getResponse().getStatus()).isEqualTo(200);
            assertThat(pendingRelease.get(COMPLETION_WAIT_SECONDS, TimeUnit.SECONDS)
                    .getResponse().getStatus()).isEqualTo(200);

            // Neither operation is lost: the released domain is history and the saved one
            // serves traffic, in whichever order the two of them ran.
            assertThat(claim(released)).isNull();
            assertThat(history(released)).hasSize(1);
            assertThat(claim(saved).clinicId()).isEqualTo(clinicA);
            assertThat(claim(saved).verified()).isTrue();
        } finally {
            pool.shutdownNow();
        }
    }

    /** Holds the per-domain platform lock in an open test transaction. */
    private void holdDomainLock(Connection connection, String domain) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DOMAIN_LOCK_SQL)) {
            statement.setString(1, domain);
            statement.execute();
        }
    }

    /** Holds the per-clinic registry lock in an open test transaction. */
    private void holdClinicRegistryLock(Connection connection, long clinicId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(CLINIC_REGISTRY_LOCK_SQL)) {
            statement.setString(1, Long.toString(clinicId));
            statement.execute();
        }
    }

    /** The current claims of a clinic that may serve traffic. */
    private List<String> verifiedClaimsOf(long clinicId) {
        return db.queryForList("""
                select dominio from dominios_clinica
                 where id_clinica = ? and liberado_en is null and verificado
                 order by dominio
                """, String.class, clinicId);
    }

    /** Every claim the clinic holds now, verified or not. */
    private int currentClaimsOf(long clinicId) {
        Integer total = db.queryForObject("""
                select count(*) from dominios_clinica
                 where id_clinica = ? and liberado_en is null
                """, Integer.class, clinicId);
        return total == null ? 0 : total;
    }

    private long insertClaim(long clinicId, String domain, boolean verified) {
        return db.queryForObject("""
                insert into dominios_clinica (dominio, id_clinica, verificado)
                values (?, ?, ?)
                returning id_dominio
                """, Long.class, domain, clinicId, verified);
    }

    private long insertReleasedClaim(long clinicId, String domain) {
        return db.queryForObject("""
                insert into dominios_clinica
                    (dominio, id_clinica, verificado, liberado_en, liberado_por)
                values (?, ?, false, now(), ?)
                returning id_dominio
                """, Long.class, domain, clinicId, platformUserId);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder release(
            long clinicId, String domain) {
        return post("/api/v1/platform/clinics/{id}/domains/{domain}/release", clinicId, domain);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder patchDomain(
            long clinicId, String domain) {
        return patch("/api/v1/platform/clinics/{id}", clinicId)
                .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customDomain\":\"" + domain + "\"}");
    }

    private void registerDomain(long clinicId, String domain) throws Exception {
        mockMvc.perform(patchDomain(clinicId, domain))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customDomain").value(domain));
    }

    private void releaseDomain(long clinicId, String domain) throws Exception {
        mockMvc.perform(release(clinicId, domain)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isOk());
    }

    /** The current claim of the domain: one row at most, the one without a release date. */
    private DomainRow claim(String domain) {
        return rows("""
                select id_clinica, verificado, liberado_en, liberado_por
                  from dominios_clinica
                 where lower(dominio) = lower(?) and liberado_en is null
                """, domain).stream().findFirst().orElse(null);
    }

    private List<DomainRow> history(String domain) {
        return rows("""
                select id_clinica, verificado, liberado_en, liberado_por
                  from dominios_clinica
                 where lower(dominio) = lower(?) and liberado_en is not null
                 order by liberado_en
                """, domain);
    }

    private List<DomainRow> rows(String sql, String domain) {
        return db.query(sql, (row, number) -> new DomainRow(
                row.getLong("id_clinica"),
                row.getBoolean("verificado"),
                row.getTimestamp("liberado_en"),
                (Long) row.getObject("liberado_por")), domain);
    }

    private int registryRows(String domain) {
        Integer total = db.queryForObject("""
                select count(*) from dominios_clinica where lower(dominio) = lower(?)
                """, Integer.class, domain);
        return total == null ? 0 : total;
    }

    private String uniqueDomain() {
        return "dominio-" + UUID.randomUUID().toString().substring(0, 8) + ".villadent.com";
    }

    private long clinicId(String slug) {
        return db.queryForObject(
                "select id_clinica from clinicas where slug = ?", Long.class, slug);
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        platformUserId = db.queryForObject(
                "select id_usuario from usuarios where correo = ?", Long.class, email);
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }

    private record DomainRow(long clinicId, boolean verified, java.sql.Timestamp releasedAt, Long releasedBy) {
    }
}
