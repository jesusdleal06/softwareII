# Custom domain release (S3)

Platform API that releases a clinic's custom domain without deleting anything. Case
`CP-RF14-20` of the test plan; implemented in
`src/test/java/co/edu/unipamplona/villadent/modules/clinics/ClinicDomainReleaseIntegrationTest.java`.

## Why

Before this change `dominios_clinica` stored one row per domain with the domain as its
primary key. Replacing a clinic's domain marked the old row unverified but kept it, so
the replaced domain could never be claimed by another clinic: only a physical delete,
which the project forbids, could free it.

The rule is now explicit:

- **Replacement preserves ownership.** `PATCH /api/v1/platform/clinics/{id}` with a new
  `customDomain` only unverifies the previous claim. The row keeps its clinic, so the
  replaced domain still answers `409 CLINIC_DOMAIN_TAKEN` to any other clinic.
- **Release frees the domain and keeps the history.** Only the platform administration
  may release a claim, and the row is never deleted: it records when and by whom it was
  released.
- **A released domain needs a fresh verification.** The next clinic that claims it starts
  unverified, so the public site does not serve that host until the claim is verified
  again. Old ownership can neither serve traffic nor block the new claim.

## Endpoint

| Method | Path | Access | Result |
| --- | --- | --- | --- |
| `POST` | `/api/v1/platform/clinics/{id}/domains/{domain}/release` | `PLATAFORMA` | `200` with the clinic summary (`PlatformClinicResponse`) |

The domain travels in the path, already normalized by the server (trimmed, lowercased and
without trailing dots), so `Citas.Villadent.com` releases `citas.villadent.com`.

Example:

```http
POST /api/v1/platform/clinics/7/domains/citas.villadent.com/release
Authorization: Bearer <platform token>
```

```json
{
  "id": 7,
  "slug": "demo2",
  "name": "Clínica Demo Dos",
  "shortName": "Demo Dos",
  "timeZone": "America/Bogota",
  "countryCode": "57",
  "active": true,
  "customDomain": null
}
```

`customDomain` in the response is the clinic's current *verified* domain, not the one just
released: releasing `citas.villadent.com` from a clinic that still holds
`agenda.villadent.com` answers `customDomain: "agenda.villadent.com"`.

### Errors

| Status | `code` | When |
| --- | --- | --- |
| `401` | — | No session |
| `403` | `FORBIDDEN` | A clinic session (`AUXILIAR` or `ODONTOLOGO`); the platform routes are `PLATAFORMA` only, exactly as `CP-RF14-13` |
| `404` | `NOT_FOUND` | The clinic does not exist |
| `409` | `CLINIC_DOMAIN_NOT_HELD` | The clinic does not hold that domain now: it belongs to another clinic, it was already released, or it was never registered |

`CLINIC_DOMAIN_NOT_HELD` is deliberate: a stale release (the domain already moved to
another clinic) changes nothing instead of freeing the new owner's claim.

## Data model (V17)

`dominios_clinica` is now an append-only claim history:

| Column | Meaning |
| --- | --- |
| `id_dominio` | Surrogate primary key of the claim row (identity) |
| `dominio`, `id_clinica`, `verificado` | Unchanged meaning: the domain, its clinic and whether it may serve traffic |
| `registrado_en` | When the clinic claimed the domain. For the claims that already existed when V17 ran it is the migration timestamp: the old table did not record the registration date, so the real date is unknown and is not invented (see *Provenance*) |
| `liberado_en`, `liberado_por` | When and by which platform user the claim was released; both stay null while the claim is current |

Atomic constraints, so no application bug can create two owners or revive a released
claim:

- `dominios_clinica_pkey` on `id_dominio`: a released claim and the next claim are
  separate rows.
- `dominios_clinica_dominio_vigente_uk` — `UNIQUE (lower(dominio)) WHERE liberado_en IS NULL`:
  one current claim per domain, case-insensitive.
- `dominios_clinica_liberado_sin_verificar_ck` — `CHECK (liberado_en IS NULL OR NOT verificado)`:
  a released claim can never be verified again, so its ownership cannot go stale.
- `dominios_clinica_liberacion_ck` — `CHECK ((liberado_en IS NULL) = (liberado_por IS NULL))`:
  a release records when and by whom together; neither half can be stored alone.
- `dominios_clinica_id_clinica_idx` for the per-clinic lookups.

The old `dominios_clinica_dominio_lower_uk` index is replaced by the partial one, because
the history rows keep their own domain value.

Claiming a domain runs in one transaction:

1. Take the registry locks of that clinic and that domain (see *Serialization of registry
   mutations*), before reading or writing any claim row.
2. Unverify the clinic's **previous** claims, never the domain being saved: saving a
   custom domain is an ordinary settings edit, not a verification.
3. When the clinic already holds that domain now, leave its verification untouched. A
   reclaimed claim therefore keeps what it has: a pending one stays pending until the
   platform verifies it, and a verified one is not revoked by an ordinary save. Only a
   domain the clinic holds since before any release keeps being verified at once, as it
   always was.
4. Otherwise insert a new claim, `verificado = false` exactly when that domain was ever
   released.

A concurrent claim by another clinic loses on the partial unique index and answers `409
CLINIC_DOMAIN_TAKEN`; a concurrent release or verification of a stale row updates zero
rows or violates the `CHECK`, so it never touches the new owner. The verification of a
reclaimed claim stays a platform operation: nothing in the settings or platform edit path
can set it.

## Serialization of registry mutations

Both paths decide from rows that the other one also rewrites, and then write them:

- A claim reads whether the domain was released before and whether the clinic holds it
  now, and it unverifies **every other current claim of the clinic**. Two saves of
  *different* domains for one clinic therefore touch the same sibling rows even though
  their own domain differs: interleaved, each one's unverify can land after the other's
  insert and the clinic is left with no verified claim, or with a row nobody meant to
  change.
- A release reads whether the clinic holds the domain now and closes exactly one claim.
- An ordinary save and a release of one domain can interleave between their read and
  their write: a release that commits in that window makes the save try to verify a claim
  the release has already closed, which
  `dominios_clinica_liberado_sin_verificar_ck` rejects, so the request would answer a
  database error instead of one of its documented statuses.

`PlatformClinicJdbcAdapter` therefore takes two transaction-scoped PostgreSQL advisory
locks, in one fixed order, before it touches any row of the registry:

```sql
-- 1. The clinic's whole domain registry: an ordinary save rewrites its sibling claims.
select pg_advisory_xact_lock(hashtext('clinica_dominios:' || ?::text));
-- 2. One domain, whichever clinic holds it: the claim decision reads its history.
select pg_advisory_xact_lock(
    hashtext('dominio_clinica:' || lower(rtrim(btrim(coalesce(?::text, ''), '.')))));
```

The guarantees, which are the ones the tests below check:

- **Same clinic.** A save and another save (any domain of that clinic), or a save and a
  release, of the same clinic never run concurrently: the second waits for the first to
  commit. After two concurrent saves of different domains, the clinic keeps both claims
  and exactly one of them is verified — the one whose save ran last.
- **Same domain, any clinic.** Claims and releases of one normalized domain serialize
  across clinics, so the history read that decides `verificado` is never stale and the
  release-versus-save window above is closed.
- **No cycle.** Both paths take clinic first and domain second, in that order and nowhere
  else, so no pair of registry mutations can wait for a lock the other already holds.
- **Parallelism kept.** Mutations of different clinics and different domains are not
  serialized against each other: the locks are per clinic and per domain, not global.
- **Transaction manager.** The adapter does not join the request's JPA transaction: it
  runs over the platform pool, which bypasses row level security, through
  `new TransactionTemplate(new DataSourceTransactionManager(platformDataSource))`. The
  advisory locks are `xact`-scoped, so they live exactly as long as that transaction and
  are released by its commit or rollback — a failed claim (`409 CLINIC_DOMAIN_TAKEN`,
  rolled back) or a stale release never leaves the registry locked. `releaseDomain` was a
  single autocommit statement; it now runs inside the same template so the locks and the
  update share one transaction.
- **Locked even when nothing exists.** A domain nobody ever claimed has no row to lock, and
  a release of a domain the clinic does not hold writes no row, so the locks are the first
  statements of each transaction: the path that finds nothing is serialized too.
- **Keys.** The domain is normalized the way the queries match it — trimmed, lowercased,
  trailing dots removed, `null` as the empty string — so `Citas.Villadent.com.` and
  `citas.villadent.com` share one lock; the clinic key is its id. Both are hashed
  (`hashtext`, 32-bit) under distinct prefixes, so a collision can only serialize two
  unrelated operations needlessly; it cannot merge two clinics' registries.

What these locks do **not** cover: the early conflict checks in
`UpdatePlatformClinicService` and `ReleaseClinicDomainService` (`findDomainOwner`,
`findById`) run outside the transaction and stay advisory — the authoritative decision is
still the one taken under the locks, with
`dominios_clinica_dominio_vigente_uk` as the last line of defence. Verifications written
outside this adapter (the platform operation that sets `verificado`) are not serialized
with it either; they are protected by the `CHECK` constraints, not by these locks.

### Provenance of the pre-existing claims

V17 cannot recover when the domains registered before it became current: `dominios_clinica`
had no timestamps. Their `registrado_en` is the migration timestamp and their
`liberado_en`/`liberado_por` stay null, so a pre-V17 claim looks exactly like a claim
registered at migration time, which is the only truthful value available. The history
starts being exact for every claim, release and re-claim created from V17 onwards.

## Routing and CORS consequences

- Verified-domain routing (`ClinicaJpaRepository.findByVerifiedDomain`,
  `findVerifiedDomains`, `findPrimaryVerifiedDomain`) ignores released rows, so only a
  current verified claim resolves a clinic.
- A released host stays a **known** host (`domainExists` keeps released rows): while no
  clinic holds it, or while the new claim is unverified, `GET /api/v1/public/clinic` with
  that `Host` answers `404 clinic_not_found` instead of falling back to the development
  default clinic. Unknown hosts keep their previous behaviour.
- CORS keeps reading verified domains only, so a released domain stops being an accepted
  origin immediately, and a freshly verified claim is accepted without a restart.

## Verification

Domain verification itself is unchanged: it is a platform operation, not part of this
API, and no settings or platform edit can perform it. The release only guarantees that a
new claim starts unverified after a release, so `CP-RF14-20` step 3 can observe `404
clinic_not_found` before the verification and `200` with the new clinic's branding after
it. An ordinary save of an already reclaimed domain keeps it exactly as the platform left
it: pending stays pending and verified stays verified.

## Tests

`ClinicDomainReleaseIntegrationTest` (PostgreSQL through Testcontainers, public API only):

- `CP-RF14-20`: `403` for the auxiliary and the dentist of the clinic, `401` without a
  session (the domain stays verified and owned); a replacement answers `200` and the
  old domain stays owned but unverified, so the other clinic gets `409
  CLINIC_DOMAIN_TAKEN`; the platform release keeps the row as history, the new claim
  answers `404 clinic_not_found` on that host until it is verified, then `200` with the
  new clinic's brand.
- A released claim cannot be released twice (`409 CLINIC_DOMAIN_NOT_HELD`) and cannot be
  verified again (database `CHECK`).
- A clinic cannot release a domain it does not hold.
- A released domain has one current claim; a third clinic gets `CLINIC_DOMAIN_TAKEN`.
- Invariant regression with inert rows (synthetic rows written by the fixture, saved
  afterwards through the ordinary platform edit only): an ordinary settings save keeps a
  pending reclaimed claim pending and still answers `404 clinic_not_found` on that host,
  and does not revoke a reclaimed claim that was already verified. A second regression
  proves the release constraint rejects a timestamp without its platform user and a user
  without the timestamp.
- Preserved behaviour: replacing a domain keeps the ownership, and re-registering a
  domain the clinic still holds keeps it verified.

### Serialization checks

Six positive checks, all against the public API, two of them with a lock held by an
ordinary transaction of the platform pool (`platformDataSource`). None of them reproduces
a corruption or attacks anything: they assert that registry mutations queue where they
must, keep flowing where they may, and leave one coherent claim.

Per-domain lock held by the test transaction:

- Claiming a domain nobody holds yet waits while that lock is held (`TimeoutException`
  after 3 s), while a claim of another domain answers `200` in the meantime, and applies
  as soon as the lock is released — verified at once, as before. This covers the
  `including when no claim exists` case.
- Releasing a domain the clinic does not hold waits on the same lock and then answers
  `409 CLINIC_DOMAIN_NOT_HELD`, leaving no row behind.
- A release and an ordinary save of one domain fired together, three rounds: both answer
  `200`, the released row stays as history, the domain ends either unheld or held by a
  fresh unverified claim, and the host keeps answering `404 clinic_not_found`. No
  interleaving produces a database error.

Per-clinic registry lock held by the test transaction:

- Saving a *different* domain of the same clinic waits for that clinic's lock, while a save
  of another clinic answers `200` in the meantime; once released it answers `200` and the
  replaced domain keeps its owner and stops being verified.
- Two concurrent saves of different domains of one clinic, three rounds: both answer `200`,
  both claims are kept and exactly one of them is verified — the one the last save wrote.
- A release and a save of another domain of the same clinic, both started behind the held
  clinic lock: both wait (`TimeoutException` after 3 s each) and both answer `200` once it
  is released, with the released domain kept as history and the saved one serving traffic,
  whichever ran first — a lock order that could deadlock would fail here instead.
