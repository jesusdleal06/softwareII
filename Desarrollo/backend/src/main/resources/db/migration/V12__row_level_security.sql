-- Row level security for every clinic-owned table (spec 4.3).
--
-- The application connects as agendapro_app, which does not bypass row level
-- security. Each transaction sets app.clinic_id with set_config(..., true), so
-- the policy narrows every read and write to the clinic of the request. When
-- app.clinic_id is unset, current_setting(...) returns NULL, no row matches and
-- the database fails closed. PostgreSQL leaves an empty string instead of NULL
-- once a pooled connection has used the setting, so NULLIF keeps the cast safe:
-- an empty value means the same as an unset one, never a syntax error.
--
-- FORCE matters: without it the table owner (the Flyway user) would bypass the
-- policies. Platform-only work uses agendapro_platform, which has BYPASSRLS.

ALTER TABLE usuarios ENABLE ROW LEVEL SECURITY;
ALTER TABLE usuarios FORCE ROW LEVEL SECURITY;
CREATE POLICY usuarios_tenant ON usuarios
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE odontologos ENABLE ROW LEVEL SECURITY;
ALTER TABLE odontologos FORCE ROW LEVEL SECURITY;
CREATE POLICY odontologos_tenant ON odontologos
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE horarios_odontologo ENABLE ROW LEVEL SECURITY;
ALTER TABLE horarios_odontologo FORCE ROW LEVEL SECURITY;
CREATE POLICY horarios_odontologo_tenant ON horarios_odontologo
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE procedimientos ENABLE ROW LEVEL SECURITY;
ALTER TABLE procedimientos FORCE ROW LEVEL SECURITY;
CREATE POLICY procedimientos_tenant ON procedimientos
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE procedimiento_odontologos ENABLE ROW LEVEL SECURITY;
ALTER TABLE procedimiento_odontologos FORCE ROW LEVEL SECURITY;
CREATE POLICY procedimiento_odontologos_tenant ON procedimiento_odontologos
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE pacientes ENABLE ROW LEVEL SECURITY;
ALTER TABLE pacientes FORCE ROW LEVEL SECURITY;
CREATE POLICY pacientes_tenant ON pacientes
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE citas ENABLE ROW LEVEL SECURITY;
ALTER TABLE citas FORCE ROW LEVEL SECURITY;
CREATE POLICY citas_tenant ON citas
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE recordatorios ENABLE ROW LEVEL SECURITY;
ALTER TABLE recordatorios FORCE ROW LEVEL SECURITY;
CREATE POLICY recordatorios_tenant ON recordatorios
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE reportes_generados ENABLE ROW LEVEL SECURITY;
ALTER TABLE reportes_generados FORCE ROW LEVEL SECURITY;
CREATE POLICY reportes_generados_tenant ON reportes_generados
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE codigos_verificacion ENABLE ROW LEVEL SECURITY;
ALTER TABLE codigos_verificacion FORCE ROW LEVEL SECURITY;
CREATE POLICY codigos_verificacion_tenant ON codigos_verificacion
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE tokens_verificacion ENABLE ROW LEVEL SECURITY;
ALTER TABLE tokens_verificacion FORCE ROW LEVEL SECURITY;
CREATE POLICY tokens_verificacion_tenant ON tokens_verificacion
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);
