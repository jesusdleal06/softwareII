ALTER TABLE clinicas
    ADD COLUMN whatsapp VARCHAR(20);

UPDATE clinicas
   SET whatsapp = telefono
 WHERE whatsapp IS NULL;
