-- Domains are stored lowercased; enforce that uniqueness on the normalized value.
CREATE UNIQUE INDEX IF NOT EXISTS dominios_clinica_dominio_lower_uk
    ON dominios_clinica (lower(dominio));
