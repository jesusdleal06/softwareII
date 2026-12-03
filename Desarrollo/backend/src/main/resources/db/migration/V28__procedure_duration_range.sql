-- RF12: the auxiliary writes how long the procedure lasts, in minutes, instead of picking
-- one of four fixed durations (30, 45, 60, 90). CP-RF12-02 pins the new rule: any whole
-- number from 5 to 480 minutes is accepted, and a value outside that range is rejected.
--
-- The old check allowed only the four prototype durations, so it is replaced instead of
-- widened: a 20-minute procedure is now valid and a 500-minute one is not. No stored row
-- is rewritten; every existing duration falls inside the new range.
ALTER TABLE procedimientos
    DROP CONSTRAINT procedimientos_duracion_check;

ALTER TABLE procedimientos
    ADD CONSTRAINT procedimientos_duracion_check CHECK (duracion_min BETWEEN 5 AND 480);
