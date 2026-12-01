-- S5: verify the email addresses that the staff registers.
--
-- The state lives in the account. `correo_verificado_en` is the moment the address
-- was proven; NULL means the account is still pending and cannot sign in.
--
-- The DEFAULT now() is part of the anti-lockout rule: a row written without the
-- column — the rows that exist when this migration runs, the fixtures of the suite
-- and any insert done by hand — is born verified, so nobody that could sign in
-- before this change is locked out after it. The API never leans on the default:
-- RegisterUserService always states the value explicitly (pending when the clinic
-- has an active mailbox, verified otherwise) and the exempt accounts (the bootstrap
-- admin and the first auxiliary of a clinic) say so in their own factory.
ALTER TABLE usuarios
    ADD COLUMN correo_verificado_en TIMESTAMPTZ DEFAULT now();

COMMENT ON COLUMN usuarios.correo_verificado_en IS
    'Moment the address was proven; NULL means the account must verify it before signing in';

-- Single-use, 24-hour confirmation link. It follows the shape of `tokens_verificacion`
-- (V9) without sharing its table: that one proves a patient's phone and this one proves
-- a staff account's address, so they have different owners, different lifetimes and
-- different readers. Only the SHA-256 hash of the token is stored; the token itself
-- lives in the link that leaves by mail.
CREATE TABLE tokens_verificacion_correo (
    id_token   BIGINT GENERATED ALWAYS AS IDENTITY,
    id_clinica BIGINT NOT NULL,
    id_usuario BIGINT NOT NULL,
    hash_token VARCHAR(64) NOT NULL,
    expira_en  TIMESTAMPTZ NOT NULL,
    usado_en   TIMESTAMPTZ,
    creado_por BIGINT,
    creado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT tokens_verificacion_correo_pk PRIMARY KEY (id_token),
    CONSTRAINT tokens_verificacion_correo_hash_uk UNIQUE (hash_token),
    CONSTRAINT tokens_verificacion_correo_clinica_fk
        FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT,
    CONSTRAINT tokens_verificacion_correo_usuario_fk
        FOREIGN KEY (id_clinica, id_usuario) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT,
    CONSTRAINT tokens_verificacion_correo_creado_por_fk
        FOREIGN KEY (id_clinica, creado_por) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT
);

-- One account accumulates one row per send (the creation and each resend), so the
-- lookup by account stays indexed.
CREATE INDEX tokens_verificacion_correo_usuario_idx
    ON tokens_verificacion_correo (id_usuario, creado_en);

-- Row level security, exactly like every other clinic-owned table in V12: the
-- application pool only consumes the tokens of the current clinic, so a link of one
-- clinic can never verify an account of another.
ALTER TABLE tokens_verificacion_correo ENABLE ROW LEVEL SECURITY;
ALTER TABLE tokens_verificacion_correo FORCE ROW LEVEL SECURITY;
CREATE POLICY tokens_verificacion_correo_tenant ON tokens_verificacion_correo
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

COMMENT ON TABLE tokens_verificacion_correo IS
    'Single-use link that proves the email of one staff account';
COMMENT ON COLUMN tokens_verificacion_correo.hash_token IS 'SHA-256 of the token; the token itself is never stored';
COMMENT ON COLUMN tokens_verificacion_correo.creado_por IS 'Staff member that requested the resend; NULL on the automatic send';
