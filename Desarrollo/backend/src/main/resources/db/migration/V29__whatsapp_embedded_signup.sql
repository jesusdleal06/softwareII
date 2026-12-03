-- WhatsApp Embedded Signup (B13)
-- Adds connection metadata to the existing credentials row and the single-use
-- Embedded Signup intents table. No row is ever physically deleted.

ALTER TABLE credenciales_whatsapp
    ADD COLUMN waba_id VARCHAR(40),
    ADD COLUMN origen VARCHAR(20) NOT NULL DEFAULT 'manual',
    ADD COLUMN estado_conexion VARCHAR(40) NOT NULL DEFAULT 'conectado',
    ADD COLUMN conectado_en TIMESTAMPTZ,
    ADD COLUMN desconectado_en TIMESTAMPTZ,
    ADD COLUMN motivo_desconexion VARCHAR(120),
    ADD COLUMN actualizado_por BIGINT REFERENCES usuarios (id_usuario) ON DELETE RESTRICT,
    ADD COLUMN actualizado_en TIMESTAMPTZ,
    ADD COLUMN pin_cifrado BYTEA;

ALTER TABLE credenciales_whatsapp
    ALTER COLUMN plantilla_recordatorio DROP NOT NULL,
    ALTER COLUMN numero_negocio DROP NOT NULL;

ALTER TABLE credenciales_whatsapp
    ADD CONSTRAINT credenciales_whatsapp_origen_check
        CHECK (origen IN ('manual', 'embedded')),
    ADD CONSTRAINT credenciales_whatsapp_estado_check
        CHECK (estado_conexion IN ('conectado', 'conectado_sin_plantillas',
                                   'requiere_reconexion', 'desconectado', 'restringido'));

CREATE UNIQUE INDEX credenciales_whatsapp_waba_id_unique
    ON credenciales_whatsapp (waba_id)
    WHERE waba_id IS NOT NULL;

COMMENT ON COLUMN credenciales_whatsapp.waba_id IS 'WhatsApp Business Account id; null for manual connections';
COMMENT ON COLUMN credenciales_whatsapp.origen IS 'manual or embedded';
COMMENT ON COLUMN credenciales_whatsapp.estado_conexion IS 'Connection state shown to the clinic';
COMMENT ON COLUMN credenciales_whatsapp.pin_cifrado IS 'Six digit PIN encrypted with the credential cipher; never returned';

CREATE TABLE intenciones_embedded_signup (
    id UUID PRIMARY KEY,
    state_hash BYTEA NOT NULL,
    id_clinica BIGINT NOT NULL REFERENCES clinicas (id_clinica) ON DELETE RESTRICT,
    id_usuario BIGINT NOT NULL REFERENCES usuarios (id_usuario) ON DELETE RESTRICT,
    creado_en TIMESTAMPTZ NOT NULL DEFAULT now(),
    expira_en TIMESTAMPTZ NOT NULL,
    usado_en TIMESTAMPTZ
);

CREATE INDEX intenciones_embedded_signup_clinic_user
    ON intenciones_embedded_signup (id_clinica, id_usuario, creado_en);

ALTER TABLE intenciones_embedded_signup ENABLE ROW LEVEL SECURITY;
ALTER TABLE intenciones_embedded_signup FORCE ROW LEVEL SECURITY;

CREATE POLICY intenciones_embedded_signup_tenant ON intenciones_embedded_signup
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

COMMENT ON TABLE intenciones_embedded_signup IS 'Single-use Embedded Signup intents; only the SHA-256 of the state is stored';
COMMENT ON COLUMN intenciones_embedded_signup.state_hash IS 'SHA-256 of the 32 random state bytes; the plain state is never stored';
COMMENT ON COLUMN intenciones_embedded_signup.expira_en IS 'Intent expiry: created_at + 10 minutes';
COMMENT ON COLUMN intenciones_embedded_signup.usado_en IS 'Set when the completion transaction commits; expired and used intents stay in the table';
