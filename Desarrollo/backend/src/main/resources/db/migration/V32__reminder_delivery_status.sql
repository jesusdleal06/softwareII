ALTER TABLE recordatorios
    ADD COLUMN id_mensaje_whatsapp VARCHAR(128),
    ADD COLUMN fecha_entrega TIMESTAMPTZ;

CREATE UNIQUE INDEX recordatorios_mensaje_whatsapp_unico
    ON recordatorios (id_clinica, id_mensaje_whatsapp)
    WHERE id_mensaje_whatsapp IS NOT NULL;
