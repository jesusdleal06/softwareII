-- Multi-tenant discriminator columns (SaaS spec AD1, section 4.2).
-- Every tenant-owned table gains id_clinica; the existing Villadent data belongs to clinic 1.
-- Cross-clinic references are made impossible through composite foreign keys.

-- ---------------------------------------------------------------------------
-- Platform role (global, not tenant-owned)
-- ---------------------------------------------------------------------------
INSERT INTO roles (nombre_rol) VALUES ('PLATAFORMA');

-- ---------------------------------------------------------------------------
-- usuarios
-- ---------------------------------------------------------------------------
ALTER TABLE usuarios ADD COLUMN id_clinica BIGINT;
UPDATE usuarios SET id_clinica = 1;
ALTER TABLE usuarios
    ADD CONSTRAINT usuarios_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;

-- Only a PLATAFORMA user may live outside a clinic. The literal 3 is the id of
-- the PLATAFORMA role inserted above (AUXILIAR = 1, ODONTOLOGO = 2 from V1).
ALTER TABLE usuarios
    ADD CONSTRAINT usuarios_clinica_rol_check CHECK (id_clinica IS NOT NULL OR id_rol = 3);

ALTER TABLE usuarios DROP CONSTRAINT usuarios_correo_key;
ALTER TABLE usuarios ADD CONSTRAINT usuarios_clinica_correo_uk UNIQUE (id_clinica, correo);
CREATE UNIQUE INDEX usuarios_plataforma_correo_uk ON usuarios (correo) WHERE id_clinica IS NULL;
ALTER TABLE usuarios ADD CONSTRAINT usuarios_clinica_id_usuario_uk UNIQUE (id_clinica, id_usuario);

-- ---------------------------------------------------------------------------
-- odontologos
-- ---------------------------------------------------------------------------
ALTER TABLE odontologos ADD COLUMN id_clinica BIGINT;
UPDATE odontologos SET id_clinica = 1;
ALTER TABLE odontologos ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE odontologos
    ADD CONSTRAINT odontologos_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE odontologos ADD CONSTRAINT odontologos_clinica_id_odontologo_uk UNIQUE (id_clinica, id_odontologo);
ALTER TABLE odontologos DROP CONSTRAINT odontologos_usuario_fk;
ALTER TABLE odontologos
    ADD CONSTRAINT odontologos_clinica_usuario_fk
        FOREIGN KEY (id_clinica, id_usuario) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT;

-- ---------------------------------------------------------------------------
-- horarios_odontologo
-- ---------------------------------------------------------------------------
ALTER TABLE horarios_odontologo ADD COLUMN id_clinica BIGINT;
UPDATE horarios_odontologo SET id_clinica = 1;
ALTER TABLE horarios_odontologo ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE horarios_odontologo
    ADD CONSTRAINT horarios_odontologo_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE horarios_odontologo DROP CONSTRAINT horarios_odontologo_odontologo_fk;
ALTER TABLE horarios_odontologo
    ADD CONSTRAINT horarios_odontologo_clinica_odontologo_fk
        FOREIGN KEY (id_clinica, id_odontologo) REFERENCES odontologos (id_clinica, id_odontologo) ON DELETE RESTRICT;

-- ---------------------------------------------------------------------------
-- procedimientos
-- ---------------------------------------------------------------------------
ALTER TABLE procedimientos ADD COLUMN id_clinica BIGINT;
UPDATE procedimientos SET id_clinica = 1;
ALTER TABLE procedimientos ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE procedimientos
    ADD CONSTRAINT procedimientos_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE procedimientos DROP CONSTRAINT procedimientos_nombre_key;
ALTER TABLE procedimientos ADD CONSTRAINT procedimientos_clinica_nombre_uk UNIQUE (id_clinica, nombre);
ALTER TABLE procedimientos ADD CONSTRAINT procedimientos_clinica_id_procedimiento_uk UNIQUE (id_clinica, id_procedimiento);

-- ---------------------------------------------------------------------------
-- procedimiento_odontologos
-- ---------------------------------------------------------------------------
ALTER TABLE procedimiento_odontologos ADD COLUMN id_clinica BIGINT;
UPDATE procedimiento_odontologos SET id_clinica = 1;
ALTER TABLE procedimiento_odontologos ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE procedimiento_odontologos
    ADD CONSTRAINT procedimiento_odontologos_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE procedimiento_odontologos DROP CONSTRAINT procedimiento_odontologos_procedimiento_fk;
ALTER TABLE procedimiento_odontologos DROP CONSTRAINT procedimiento_odontologos_odontologo_fk;
ALTER TABLE procedimiento_odontologos
    ADD CONSTRAINT procedimiento_odontologos_clinica_procedimiento_fk
        FOREIGN KEY (id_clinica, id_procedimiento) REFERENCES procedimientos (id_clinica, id_procedimiento) ON DELETE RESTRICT;
ALTER TABLE procedimiento_odontologos
    ADD CONSTRAINT procedimiento_odontologos_clinica_odontologo_fk
        FOREIGN KEY (id_clinica, id_odontologo) REFERENCES odontologos (id_clinica, id_odontologo) ON DELETE RESTRICT;
DROP INDEX procedimiento_odontologos_odontologo_idx;
CREATE INDEX procedimiento_odontologos_odontologo_idx ON procedimiento_odontologos (id_clinica, id_odontologo);

-- ---------------------------------------------------------------------------
-- pacientes
-- ---------------------------------------------------------------------------
ALTER TABLE pacientes ADD COLUMN id_clinica BIGINT;
UPDATE pacientes SET id_clinica = 1;
ALTER TABLE pacientes ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE pacientes
    ADD CONSTRAINT pacientes_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE pacientes DROP CONSTRAINT pacientes_telefono_key;
ALTER TABLE pacientes ADD CONSTRAINT pacientes_clinica_telefono_uk UNIQUE (id_clinica, telefono);
ALTER TABLE pacientes ADD CONSTRAINT pacientes_clinica_id_paciente_uk UNIQUE (id_clinica, id_paciente);

-- ---------------------------------------------------------------------------
-- citas
-- ---------------------------------------------------------------------------
ALTER TABLE citas ADD COLUMN id_clinica BIGINT;
UPDATE citas SET id_clinica = 1;
ALTER TABLE citas ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE citas
    ADD CONSTRAINT citas_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE citas DROP CONSTRAINT citas_codigo_key;
ALTER TABLE citas ADD CONSTRAINT citas_clinica_codigo_uk UNIQUE (id_clinica, codigo);
ALTER TABLE citas ADD CONSTRAINT citas_clinica_id_cita_uk UNIQUE (id_clinica, id_cita);
ALTER TABLE citas DROP CONSTRAINT citas_paciente_fk;
ALTER TABLE citas DROP CONSTRAINT citas_odontologo_fk;
ALTER TABLE citas DROP CONSTRAINT citas_procedimiento_fk;
ALTER TABLE citas
    ADD CONSTRAINT citas_clinica_paciente_fk
        FOREIGN KEY (id_clinica, id_paciente) REFERENCES pacientes (id_clinica, id_paciente) ON DELETE RESTRICT;
ALTER TABLE citas
    ADD CONSTRAINT citas_clinica_odontologo_fk
        FOREIGN KEY (id_clinica, id_odontologo) REFERENCES odontologos (id_clinica, id_odontologo) ON DELETE RESTRICT;
ALTER TABLE citas
    ADD CONSTRAINT citas_clinica_procedimiento_fk
        FOREIGN KEY (id_clinica, id_procedimiento) REFERENCES procedimientos (id_clinica, id_procedimiento) ON DELETE RESTRICT;
DROP INDEX citas_odontologo_fecha_idx;
DROP INDEX citas_paciente_idx;
DROP INDEX citas_fecha_idx;
CREATE INDEX citas_odontologo_fecha_idx ON citas (id_clinica, id_odontologo, fecha);
CREATE INDEX citas_paciente_idx ON citas (id_clinica, id_paciente);
CREATE INDEX citas_fecha_idx ON citas (id_clinica, fecha);
-- citas_sin_cruce is intentionally left untouched.

-- ---------------------------------------------------------------------------
-- recordatorios
-- ---------------------------------------------------------------------------
ALTER TABLE recordatorios ADD COLUMN id_clinica BIGINT;
UPDATE recordatorios SET id_clinica = 1;
ALTER TABLE recordatorios ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE recordatorios
    ADD CONSTRAINT recordatorios_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE recordatorios DROP CONSTRAINT recordatorios_cita_fk;
ALTER TABLE recordatorios
    ADD CONSTRAINT recordatorios_clinica_cita_fk
        FOREIGN KEY (id_clinica, id_cita) REFERENCES citas (id_clinica, id_cita) ON DELETE RESTRICT;
-- recordatorios_programado_unico and recordatorios_pendientes_idx are unchanged.

-- ---------------------------------------------------------------------------
-- reportes_generados
-- ---------------------------------------------------------------------------
ALTER TABLE reportes_generados ADD COLUMN id_clinica BIGINT;
UPDATE reportes_generados SET id_clinica = 1;
ALTER TABLE reportes_generados ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE reportes_generados
    ADD CONSTRAINT reportes_generados_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
ALTER TABLE reportes_generados DROP CONSTRAINT reportes_generados_id_odontologo_fkey;
ALTER TABLE reportes_generados DROP CONSTRAINT reportes_generados_id_usuario_fkey;
ALTER TABLE reportes_generados
    ADD CONSTRAINT reportes_generados_clinica_odontologo_fk
        FOREIGN KEY (id_clinica, id_odontologo) REFERENCES odontologos (id_clinica, id_odontologo) ON DELETE RESTRICT;
ALTER TABLE reportes_generados
    ADD CONSTRAINT reportes_generados_clinica_usuario_fk
        FOREIGN KEY (id_clinica, id_usuario) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT;
DROP INDEX reportes_generados_recientes_idx;
CREATE INDEX reportes_generados_recientes_idx ON reportes_generados (id_clinica, generado_en DESC, id DESC);

-- ---------------------------------------------------------------------------
-- codigos_verificacion
-- ---------------------------------------------------------------------------
ALTER TABLE codigos_verificacion ADD COLUMN id_clinica BIGINT;
UPDATE codigos_verificacion SET id_clinica = 1;
ALTER TABLE codigos_verificacion ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE codigos_verificacion
    ADD CONSTRAINT codigos_verificacion_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
DROP INDEX codigos_verificacion_telefono_idx;
DROP INDEX codigos_verificacion_ip_idx;
CREATE INDEX codigos_verificacion_telefono_idx ON codigos_verificacion (id_clinica, telefono, creado_en);
CREATE INDEX codigos_verificacion_ip_idx ON codigos_verificacion (id_clinica, ip_cliente, creado_en);

-- ---------------------------------------------------------------------------
-- tokens_verificacion
-- ---------------------------------------------------------------------------
ALTER TABLE tokens_verificacion ADD COLUMN id_clinica BIGINT;
UPDATE tokens_verificacion SET id_clinica = 1;
ALTER TABLE tokens_verificacion ALTER COLUMN id_clinica SET NOT NULL;
ALTER TABLE tokens_verificacion
    ADD CONSTRAINT tokens_verificacion_clinica_fk FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT;
DROP INDEX tokens_verificacion_telefono_idx;
CREATE INDEX tokens_verificacion_telefono_idx ON tokens_verificacion (id_clinica, telefono);
