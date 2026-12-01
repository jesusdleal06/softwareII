-- S1–S5: the AUXILIAR role gets a profile of her own, published in "Nuestro equipo".
--
-- The assistant never uses `odontologos`: CP-RF13-02 expects adding her from the staff
-- panel to leave that table untouched, so her names, photo and description live here,
-- linked to her account by the composite (id_clinica, id_usuario) key that `usuarios`
-- already makes unique (usuarios_clinica_id_usuario_uk).
--
-- The full name is derived from the four name columns, so there is no `nombre` column to
-- keep in sync: `fullName` joins only the parts that are present. The legacy account name
-- is split with the same rules as V5 (dentists), except that nothing is stripped: an
-- assistant is never written with the "Dra." prefix, so a literal token stays literal.
CREATE TABLE auxiliares (
    id_auxiliar       BIGINT GENERATED ALWAYS AS IDENTITY,
    id_clinica        BIGINT NOT NULL,
    id_usuario        BIGINT NOT NULL,
    primer_nombre     TEXT,
    segundo_nombre    TEXT,
    primer_apellido   TEXT,
    segundo_apellido  TEXT,
    foto_url          TEXT,
    foto_public_id    TEXT,
    descripcion       VARCHAR(500),
    activo            BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en         TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT auxiliares_pk PRIMARY KEY (id_auxiliar),
    CONSTRAINT auxiliares_clinica_fk
        FOREIGN KEY (id_clinica) REFERENCES clinicas (id_clinica) ON DELETE RESTRICT,
    -- One profile per account, and the profile of an account can only be read/written
    -- from the clinic that account belongs to.
    CONSTRAINT auxiliares_clinica_usuario_uk UNIQUE (id_clinica, id_usuario),
    CONSTRAINT auxiliares_clinica_usuario_fk
        FOREIGN KEY (id_clinica, id_usuario) REFERENCES usuarios (id_clinica, id_usuario) ON DELETE RESTRICT,
    -- Same shape as the other clinic-owned tables (V11): the pair is referenced from
    -- reports and audits without crossing clinics.
    CONSTRAINT auxiliares_clinica_id_auxiliar_uk UNIQUE (id_clinica, id_auxiliar)
);

COMMENT ON TABLE auxiliares IS
    'Profile of the AUXILIAR role: names, photo and description shown in the public team';

-- Backfill: every existing assistant account gets its profile from the account name, so
-- nobody needs to fill the form by hand after the migration. An account born deactivated
-- keeps its profile deactivated, mirroring `usuarios.activo` like every other catalog row.
WITH assistants AS (
    SELECT u.id_clinica,
           u.id_usuario,
           u.activo,
           regexp_split_to_array(
               btrim(regexp_replace(u.nombre, '[[:space:]]+', ' ', 'g')),
               ' ') AS parts
    FROM usuarios AS u
    JOIN roles AS r ON r.id_rol = u.id_rol
    WHERE r.nombre_rol = 'AUXILIAR'
      AND u.id_clinica IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM auxiliares AS a
          WHERE a.id_clinica = u.id_clinica AND a.id_usuario = u.id_usuario
      )
)
INSERT INTO auxiliares (id_clinica, id_usuario, primer_nombre, segundo_nombre, primer_apellido, segundo_apellido,
                        activo)
SELECT id_clinica,
       id_usuario,
       parts[1],
       CASE WHEN cardinality(parts) >= 4
           THEN array_to_string(parts[2:cardinality(parts) - 2], ' ') END,
       CASE WHEN cardinality(parts) = 2 THEN parts[2]
            WHEN cardinality(parts) >= 3 THEN parts[cardinality(parts) - 1] END,
       CASE WHEN cardinality(parts) >= 3 THEN parts[cardinality(parts)] END,
       activo
FROM assistants;

-- Row level security, exactly like every clinic-owned table of V12: a request only reads
-- and writes the profiles of its own clinic, and an unset app.clinic_id fails closed.
ALTER TABLE auxiliares ENABLE ROW LEVEL SECURITY;
ALTER TABLE auxiliares FORCE ROW LEVEL SECURITY;
CREATE POLICY auxiliares_tenant ON auxiliares
    USING (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint)
    WITH CHECK (id_clinica = NULLIF(current_setting('app.clinic_id', true), '')::bigint);
