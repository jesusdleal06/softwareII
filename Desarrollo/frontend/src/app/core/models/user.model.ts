/**
 * Staff role. Values are the Spanish labels shown in the UI; the backend names them
 * `AUXILIAR`, `ODONTOLOGO` and `PLATAFORMA` in the `role` claim of the JWT.
 * `Plataforma` is the platform administrator (S8): it belongs to no clinic and only
 * opens the platform screens.
 */
export type Role = 'Auxiliar administrativa' | 'Odontóloga' | 'Plataforma';

export interface User {
  email: string;
  password: string;
  name: string;
  role: Role;
  dentistId?: string;
}

/** Authenticated user without credentials. */
export interface Session {
  email: string;
  name: string;
  role: Role;
  /** Backend user id. */
  userId?: string;
  /** The dentist row linked to an ODONTOLOGO user. */
  dentistId?: string;
  /** Bearer token returned by the API. */
  token?: string;
}
