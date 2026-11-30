-- S4: SMTP credentials per clinic, the sibling table of `credenciales_whatsapp`.
--
-- The mailbox belongs to the clinic: identity mail (verification and the second
-- factor) leaves through the account the platform registered for that clinic, never
-- through one global sender. `secreto_cifrado` holds the *application password*
-- encrypted with AES-GCM and APP_CREDENTIALS_KEY, never the account password of the
-- person who owns the mailbox.
--
-- No row is seeded on purpose: a clinic without a row simply has no mailbox, and the
-- senders report it through the same "not configured" path as WhatsApp.

CREATE TABLE credenciales_correo (
    id_clinica       BIGINT PRIMARY KEY REFERENCES clinicas ON DELETE RESTRICT,
    host             VARCHAR(255) NOT NULL,
    puerto           INTEGER NOT NULL CHECK (puerto BETWEEN 1 AND 65535),
    usuario          VARCHAR(255) NOT NULL,
    secreto_cifrado  BYTEA NOT NULL,
    remitente        VARCHAR(255) NOT NULL,
    remitente_nombre VARCHAR(120),
    activo           BOOLEAN NOT NULL DEFAULT TRUE,
    creado_por       BIGINT REFERENCES usuarios (id_usuario) ON DELETE RESTRICT,
    creado_en        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Row level security, exactly like the other clinic-owned tables of V12: the
-- application pool only reads and writes the row of the current clinic, so one
-- clinic can never send through the mailbox of another. The platform pool bypasses
-- it (BYPASSRLS), which is how the platform screen writes the row.
ALTER TABLE credenciales_correo ENABLE ROW LEVEL SECURITY;
ALTER TABLE credenciales_correo FORCE ROW LEVEL SECURITY;
CREATE POLICY credenciales_correo_tenant ON credenciales_correo
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

COMMENT ON TABLE credenciales_correo IS 'SMTP mailbox of one clinic for identity mail';
COMMENT ON COLUMN credenciales_correo.secreto_cifrado IS 'Application password, encrypted with AES-GCM';
COMMENT ON COLUMN credenciales_correo.creado_por IS 'Platform user that registered the credentials';
