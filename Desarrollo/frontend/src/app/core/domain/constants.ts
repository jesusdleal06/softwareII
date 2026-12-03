/** Grid used by the UI when it previews fixed opening hours. */
export const SLOT_INTERVAL_MINUTES = 30;

/**
 * The auxiliary writes how long each procedure lasts, in whole minutes (CP-RF12-02).
 * The bounds keep the value realistic and the hour grid renderable; the backend applies
 * the same range over the API.
 */
export const PROCEDURE_MIN_MINUTES = 5;
export const PROCEDURE_MAX_MINUTES = 480;

/** Exact rejection message CP-RF12-02 pins, shared by the form and the API. */
export const PROCEDURE_DURATION_RANGE_MESSAGE =
  'La duración del procedimiento debe estar entre 5 y 480 minutos.';
