-- S1/S2: the auxiliar has a position of her own ("Auxiliar administrativa",
-- "Recepcionista", ...) that she edits from her profile and that the public team card
-- shows under her name. It is not the role label: it is free text, so it lives in
-- `auxiliares` next to the description.
--
-- The default is set on the column (not only in the code) so every row that already
-- exists, and every row inserted by a path that does not know about the position yet
-- (staff panel, bootstrap, provisioning, demo data), starts with the same value that
-- `AssistantProfile.DEFAULT_POSITION` returns.
ALTER TABLE auxiliares
    ADD COLUMN cargo VARCHAR(80) NOT NULL DEFAULT 'Auxiliar administrativa';

COMMENT ON COLUMN auxiliares.cargo IS
    'Position of the assistant shown in «Nuestro equipo», editable by her in her own profile';
