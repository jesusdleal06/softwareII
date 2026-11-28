CREATE TABLE clinicas (
    id_clinica      BIGSERIAL PRIMARY KEY,
    slug            VARCHAR(63) NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]([a-z0-9-]*[a-z0-9])?$'),
    nombre          VARCHAR(150) NOT NULL,
    nombre_corto    VARCHAR(60)  NOT NULL,
    direccion       VARCHAR(255),
    telefono        VARCHAR(20),
    zona_horaria    VARCHAR(64)  NOT NULL DEFAULT 'America/Bogota',
    codigo_pais     VARCHAR(4)   NOT NULL DEFAULT '57',
    prefijo_cita    VARCHAR(6)   NOT NULL DEFAULT 'VD',
    siguiente_cita  INTEGER      NOT NULL DEFAULT 1001,
    plan            VARCHAR(20)  NOT NULL DEFAULT 'BASICO',
    activa          BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE dominios_clinica (
    dominio     VARCHAR(253) PRIMARY KEY,
    id_clinica  BIGINT NOT NULL REFERENCES clinicas ON DELETE RESTRICT,
    verificado  BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE horarios_clinica (
    id_horario   BIGSERIAL PRIMARY KEY,
    id_clinica   BIGINT NOT NULL REFERENCES clinicas ON DELETE RESTRICT,
    dia_semana   SMALLINT NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
    nombre_turno VARCHAR(30) NOT NULL,
    hora_inicio  TIME NOT NULL,
    hora_fin     TIME NOT NULL CHECK (hora_fin > hora_inicio),
    activo       BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE configuracion_clinica (
    id_clinica             BIGINT PRIMARY KEY REFERENCES clinicas ON DELETE RESTRICT,
    logo_url               VARCHAR(500),
    logo_oscuro_url        VARCHAR(500),
    color_primario         VARCHAR(7)  CHECK (color_primario ~ '^#[0-9a-fA-F]{6}$'),
    descripcion_sitio      VARCHAR(300),
    politica_privacidad    TEXT,
    recordatorio_dia_antes TIME NOT NULL DEFAULT '18:00',
    recordatorio_mismo_dia TIME NOT NULL DEFAULT '08:00'
);

CREATE TABLE credenciales_whatsapp (
    id_clinica                BIGINT PRIMARY KEY REFERENCES clinicas ON DELETE RESTRICT,
    phone_number_id           VARCHAR(40) NOT NULL UNIQUE,
    numero_negocio            VARCHAR(20) NOT NULL,
    token_cifrado             BYTEA NOT NULL,
    plantilla_recordatorio    VARCHAR(100) NOT NULL,
    plantilla_verificacion    VARCHAR(100),
    idioma_plantilla          VARCHAR(10) NOT NULL DEFAULT 'es',
    activo                    BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO clinicas (id_clinica, slug, nombre, nombre_corto, direccion, telefono, prefijo_cita)
VALUES (1, 'villadent', 'Centro Odontológico Villadent', 'Villadent',
        'Cra. 10 #21-14, Villa Del Rosario, Norte de Santander, Colombia', '+57 314 4223133', 'VD');

SELECT setval('clinicas_id_clinica_seq', 1);

INSERT INTO horarios_clinica (id_clinica, dia_semana, nombre_turno, hora_inicio, hora_fin)
VALUES
    (1, 1, 'Mañana', '08:00', '12:00'),
    (1, 1, 'Tarde',  '14:00', '18:00'),
    (1, 2, 'Mañana', '08:00', '12:00'),
    (1, 2, 'Tarde',  '14:00', '18:00'),
    (1, 3, 'Mañana', '08:00', '12:00'),
    (1, 3, 'Tarde',  '14:00', '18:00'),
    (1, 4, 'Mañana', '08:00', '12:00'),
    (1, 4, 'Tarde',  '14:00', '18:00'),
    (1, 5, 'Mañana', '08:00', '12:00'),
    (1, 5, 'Tarde',  '14:00', '18:00'),
    (1, 7, 'Mañana', '08:00', '13:00');

INSERT INTO configuracion_clinica (
    id_clinica,
    logo_url,
    logo_oscuro_url,
    color_primario,
    descripcion_sitio,
    politica_privacidad,
    recordatorio_dia_antes,
    recordatorio_mismo_dia
)
VALUES (
    1,
    '/brand/villadent-logo.png',
    '/brand/villadent-logo-dark.png',
    '#0E7490',
    'Odontología integral para toda la familia en Villa del Rosario.',
    E'# Política de privacidad\n\nVilladent trata los datos personales de sus pacientes únicamente para gestionar las citas y enviar los recordatorios correspondientes. Los datos no se comparten con terceros sin autorización.',
    '18:00',
    '08:00'
);

UPDATE clinicas
SET siguiente_cita = (
    SELECT CASE WHEN is_called THEN last_value + 1 ELSE last_value END
    FROM citas_codigo_seq
)
WHERE id_clinica = 1;
