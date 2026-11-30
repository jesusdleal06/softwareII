-- E4: second clinic brand token. `color_primario` already exists; the accent is the
-- quiet fill the clinic shows on selected/hover surfaces in the light theme. The
-- dark theme keeps the palette's own accent, so this column is never read there.
ALTER TABLE configuracion_clinica
    ADD COLUMN color_acento VARCHAR(7)
        CHECK (color_acento IS NULL OR color_acento ~ '^#[0-9a-fA-F]{6}$');
