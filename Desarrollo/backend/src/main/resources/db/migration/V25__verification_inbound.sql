-- Inbound phone verification (RF02): the patient sends the WhatsApp code and the webhook matches it.
-- The opaque verification id is stored only as a hash, and the lifecycle moves from `usado` to `estado`.

ALTER TABLE codigos_verificacion ADD COLUMN hash_verificacion VARCHAR(64);

UPDATE codigos_verificacion SET hash_verificacion = md5(id_codigo::text);

ALTER TABLE codigos_verificacion ALTER COLUMN hash_verificacion SET NOT NULL;

ALTER TABLE codigos_verificacion
    ADD CONSTRAINT codigos_verificacion_hash_verificacion_uk UNIQUE (hash_verificacion);

ALTER TABLE codigos_verificacion ADD COLUMN estado VARCHAR(16) NOT NULL DEFAULT 'PENDING';

UPDATE codigos_verificacion SET estado = 'CONSUMED' WHERE usado = TRUE;

ALTER TABLE codigos_verificacion DROP COLUMN usado;
