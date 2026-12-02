-- RF15: the staff recover and change their own password.
--
-- The temporary flag on the account is what the API enforces: while it is true, the
-- login works but every call except PUT /api/v1/auth/password answers 403. The reset and
-- change flows clear it. It defaults to false, so no existing row changes behavior.
ALTER TABLE usuarios
    ADD COLUMN debe_cambiar_password BOOLEAN NOT NULL DEFAULT false;

COMMENT ON COLUMN usuarios.debe_cambiar_password IS
    'True while a temporary password handed out by the platform must be changed';

-- Single-use, one-hour reset link. It follows the shape of `tokens_verificacion_correo`
-- (V22) without sharing its table: that one proves an address, this one proves the owner
-- of an account and lets it choose a new password. Only the SHA-256 hash is stored; the
-- token itself only travels in the mail.
CREATE TABLE tokens_restablecimiento_password (
    id_token   BIGINT GENERATED ALWAYS AS IDENTITY,
    id_clinica BIGINT NOT NULL,
    id_usuario BIGINT NOT NULL,
    hash_token VARCHAR(64) NOT NULL,
    expira_en  TIMESTAMPTZ NOT NULL,
    usado_en   TIMESTAMPTZ,
    creado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT tokens_restablecimiento_password_pk PRIMARY KEY (id_token),
    CONSTRAINT tokens_restablecimiento_password_hash_uk UNIQUE (hash_token),
    CONSTRAINT tokens_restablecimiento_password_clinica_fk
        FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT,
    CONSTRAINT tokens_restablecimiento_password_usuario_fk
        FOREIGN KEY (id_clinica, id_usuario) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT
);

-- One account accumulates one row per send, so the lookup by account stays indexed.
CREATE INDEX tokens_restablecimiento_password_usuario_idx
    ON tokens_restablecimiento_password (id_usuario, creado_en);

-- Row level security, exactly like every other clinic-owned table in V12: the
-- application pool only consumes the tokens of the current clinic, so a link of one
-- clinic can never reset an account of another. The public reset lookup uses the
-- platform pool and names the clinic from the token row, exactly like V22.
ALTER TABLE tokens_restablecimiento_password ENABLE ROW LEVEL SECURITY;
ALTER TABLE tokens_restablecimiento_password FORCE ROW LEVEL SECURITY;
CREATE POLICY tokens_restablecimiento_password_tenant ON tokens_restablecimiento_password
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

COMMENT ON TABLE tokens_restablecimiento_password IS
    'Single-use link that lets one staff account choose a new password';
COMMENT ON COLUMN tokens_restablecimiento_password.hash_token IS
    'SHA-256 of the token; the token itself is never stored';
