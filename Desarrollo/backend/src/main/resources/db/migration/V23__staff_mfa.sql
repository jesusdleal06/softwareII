-- S3: second factor for the staff accounts (TOTP, RFC 6238).
--
-- The factor lives in the account, next to the email state added by V22:
--
--   * `totp_secret_cifrado` holds the shared secret, encrypted with AES-GCM and
--     APP_CREDENTIALS_KEY, exactly like the WhatsApp token and the SMTP password.
--     NULL means the account has no factor configured.
--   * `totp_activado_en` is the moment the factor started working. NULL means it is
--     only configured, so it is not required at login yet and the code of the
--     authenticator app has not been proven once. A factor is only "active" when
--     both columns are set.
--   * `totp_ultimo_paso` is the last RFC 6238 step accepted for that account. It is
--     the replay guard: a code whose step is not greater than this value is refused,
--     so a code observed by a third party cannot be used a second time inside its
--     30 second window.
--
-- All three columns are nullable and nothing is backfilled on purpose: every account
-- that exists when this migration runs keeps signing in exactly like before.
ALTER TABLE usuarios
    ADD COLUMN totp_secret_cifrado BYTEA,
    ADD COLUMN totp_activado_en TIMESTAMPTZ,
    ADD COLUMN totp_ultimo_paso BIGINT;

COMMENT ON COLUMN usuarios.totp_secret_cifrado IS
    'TOTP shared secret, encrypted with AES-GCM and APP_CREDENTIALS_KEY; NULL means no factor';
COMMENT ON COLUMN usuarios.totp_activado_en IS
    'Moment the second factor was proven and became active; NULL means configured but not active';
COMMENT ON COLUMN usuarios.totp_ultimo_paso IS
    'Last RFC 6238 step accepted for this account; guards against a repeated code';

-- Single-use recovery codes. Only the SHA-256 hash of each code is stored, never the
-- code itself: the ten codes are shown once, when the factor is configured, and can
-- never be read back from the database.
--
-- `id_clinica` is nullable for the same reason `usuarios.id_clinica` is: a PLATAFORMA
-- account lives outside every clinic, so it has no tenant to point at. Its codes are
-- written and read through the platform pool, which bypasses row level security,
-- like the platform user row itself. For every clinic account the column is set and
-- the composite foreign key keeps the code in the clinic of its owner.
CREATE TABLE codigos_recuperacion_mfa (
    id_codigo   BIGINT GENERATED ALWAYS AS IDENTITY,
    id_usuario  BIGINT NOT NULL,
    id_clinica  BIGINT,
    hash_codigo CHAR(64) NOT NULL,
    usado_en    TIMESTAMPTZ,
    creado_en   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT codigos_recuperacion_mfa_pk PRIMARY KEY (id_codigo),
    CONSTRAINT codigos_recuperacion_mfa_clinica_fk
        FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT,
    -- MATCH SIMPLE, like every other composite key of the schema: for a platform
    -- account (NULL clinic) only the existence of the account would be unchecked, and
    -- `usuarios` rows are never deleted (section 7), so nothing is lost there.
    CONSTRAINT codigos_recuperacion_mfa_usuario_fk
        FOREIGN KEY (id_clinica, id_usuario) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT
);

-- One account accumulates one row per configuration (the ten codes of each
-- enrollment), so the lookup by account stays indexed.
CREATE INDEX codigos_recuperacion_mfa_usuario_idx
    ON codigos_recuperacion_mfa (id_usuario, creado_en);

-- Row level security, exactly like every other clinic-owned table in V12: the
-- application pool only consumes the codes of the current clinic, so a code of one
-- clinic can never open the session of another. The platform rows (NULL clinic) are
-- invisible to it and are reached through the platform pool, as with `usuarios`.
ALTER TABLE codigos_recuperacion_mfa ENABLE ROW LEVEL SECURITY;
ALTER TABLE codigos_recuperacion_mfa FORCE ROW LEVEL SECURITY;
CREATE POLICY codigos_recuperacion_mfa_tenant ON codigos_recuperacion_mfa
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

COMMENT ON TABLE codigos_recuperacion_mfa IS
    'Single-use recovery codes of the staff second factor; only the hash is stored';
COMMENT ON COLUMN codigos_recuperacion_mfa.hash_codigo IS
    'SHA-256 of the normalized code; the code itself is only shown once';
COMMENT ON COLUMN codigos_recuperacion_mfa.usado_en IS
    'Moment the code was used or superseded by a new enrollment; NULL means still usable';
