-- Auditing required by the multi-tenant spec (section 8): who created a clinic and
-- who registered its WhatsApp credentials. Both columns stay nullable because the
-- seeded clinic 1 and the one-time legacy migration predate them.
ALTER TABLE clinicas
    ADD COLUMN creado_por BIGINT REFERENCES usuarios (id_usuario) ON DELETE RESTRICT;

ALTER TABLE credenciales_whatsapp
    ADD COLUMN creado_por BIGINT REFERENCES usuarios (id_usuario) ON DELETE RESTRICT;

ALTER TABLE credenciales_whatsapp
    ADD COLUMN creado_en TIMESTAMPTZ NOT NULL DEFAULT now();

COMMENT ON COLUMN clinicas.creado_por IS 'Platform user that provisioned the clinic';
COMMENT ON COLUMN credenciales_whatsapp.creado_por IS 'Platform user that registered the credentials';
