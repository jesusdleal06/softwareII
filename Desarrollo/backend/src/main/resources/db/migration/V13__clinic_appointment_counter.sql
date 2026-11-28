-- The appointment code is now issued from clinicas.siguiente_cita (spec 5.4).
-- Appointments may have been created since V10 seeded the counter, so bring it in
-- line with the sequence clinic 1 used before, and never move it backwards.
UPDATE clinicas
   SET siguiente_cita = GREATEST(
           siguiente_cita,
           (SELECT CASE WHEN is_called THEN last_value + 1 ELSE last_value END
              FROM citas_codigo_seq))
 WHERE id_clinica = 1;
