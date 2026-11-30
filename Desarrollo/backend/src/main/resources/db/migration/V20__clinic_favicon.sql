-- S2: the browser tab icon of the clinic. It is uploaded apart from the logo, so it
-- keeps its own column: the settings payload replaces the whole brand and must never
-- carry the favicon. Nullable and without backfill: a clinic without a favicon keeps
-- using the site's own icon.
ALTER TABLE configuracion_clinica
    ADD COLUMN favicon_url VARCHAR(500);
