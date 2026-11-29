-- A14: cleanup of the legacy clinic schedule (spec section 4.4).
--
-- horarios_odontologo no longer represents the clinic schedule. The clinic schedule lives
-- in horarios_clinica (with configuracion_clinica), and a horarios_odontologo row is only
-- a dentist's own availability, validated against horarios_clinica by the domain (A4).
--
-- What this migration does:
--   1. It documents the new meaning of horarios_odontologo, so the table is not read as
--      the clinic schedule again.
--   2. It drops citas_codigo_seq, the global appointment counter. Appointment codes have
--      been issued per clinic from clinicas.siguiente_cita since V10/V13, and no
--      migration after V13 nor any Java code reads the sequence (checked with grep).
--      V2 created it and V10/V13 copied its last value; those migrations already ran, so
--      dropping it now changes no stored appointment code. IF EXISTS makes it idempotent.
--
-- What this migration does NOT do:
--   - It does not delete, move, rewrite or re-create a single horarios_odontologo row.
--     The rows V7 added (Sunday 08:00-13:00 for every dentist) and the Saturday rows V7
--     deactivated are the clinic's dentists' data, so they stay exactly as they are even
--     where they differ from horarios_clinica; correcting them is a business decision,
--     not a cleanup.
--   - It does not touch citas, pacientes or clinicas, and it deletes no catalog row.
--
-- Risk (item 1 of the task doc): this removes a database object and is not reversible
-- without a verified backup of the database taken before applying it. Its last value is
-- already preserved in clinicas.siguiente_cita, so no appointment code is lost.

DROP SEQUENCE IF EXISTS citas_codigo_seq;

COMMENT ON TABLE horarios_odontologo IS
    'Dentist availability validated against horarios_clinica; it is no longer the clinic schedule (see horarios_clinica)';
