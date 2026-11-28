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
--
-- The clinic catalog (clinicas, dominios_clinica) is the only exception to the
-- read policy: the tenant filter resolves the clinic from the Host of a public
-- request before any clinic is selected, so those two tables stay readable for
-- SELECT. Their writes are still limited to the current clinic for the
-- application role.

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

-- Clinic configuration and scheduling by clinic. These are read and written
-- with the clinic already resolved, so the normal tenant policy applies.
ALTER TABLE horarios_clinica ENABLE ROW LEVEL SECURITY;
ALTER TABLE horarios_clinica FORCE ROW LEVEL SECURITY;
CREATE POLICY horarios_clinica_tenant ON horarios_clinica
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE configuracion_clinica ENABLE ROW LEVEL SECURITY;
ALTER TABLE configuracion_clinica FORCE ROW LEVEL SECURITY;
CREATE POLICY configuracion_clinica_tenant ON configuracion_clinica
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE credenciales_whatsapp ENABLE ROW LEVEL SECURITY;
ALTER TABLE credenciales_whatsapp FORCE ROW LEVEL SECURITY;
CREATE POLICY credenciales_whatsapp_tenant ON credenciales_whatsapp
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

-- The clinic catalog and its custom domains must be readable before a clinic is
-- resolved: the tenant filter looks them up from the Host of a public request.
-- Reads are therefore permissive; writes still only touch the current clinic for
-- the application role, and platform administration uses agendapro_platform.
ALTER TABLE clinicas ENABLE ROW LEVEL SECURITY;
ALTER TABLE clinicas FORCE ROW LEVEL SECURITY;
CREATE POLICY clinicas_read ON clinicas FOR SELECT USING (true);
CREATE POLICY clinicas_tenant ON clinicas
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

ALTER TABLE dominios_clinica ENABLE ROW LEVEL SECURITY;
ALTER TABLE dominios_clinica FORCE ROW LEVEL SECURITY;
CREATE POLICY dominios_clinica_read ON dominios_clinica FOR SELECT USING (true);
CREATE POLICY dominios_clinica_tenant ON dominios_clinica
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);

-- The application role must never write the migration ledger or the role
-- catalog; both belong to the migration/owner path. Guarded so a database
-- migrated before the roles exist still applies this migration (the operation
-- script revokes again after it creates them).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'agendapro_app') THEN
        IF to_regclass('public.flyway_schema_history') IS NOT NULL THEN
            EXECUTE 'REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM agendapro_app';
        END IF;
        IF to_regclass('public.roles') IS NOT NULL THEN
            EXECUTE 'REVOKE INSERT, UPDATE, DELETE ON public.roles FROM agendapro_app';
        END IF;
    END IF;
END
$$;
