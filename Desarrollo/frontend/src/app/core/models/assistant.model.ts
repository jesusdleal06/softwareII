export interface Assistant {
  id: string;
  name: string;
  /** Her own position («Auxiliar administrativa»), shown under her name. */
  position: string;
  description: string;
  initials: string;
  /** Cloudinary photo URL; null when the assistant has not uploaded one. */
  photoUrl: string | null;
}

/** GET/PUT /api/v1/assistants/me/profile mapped for the profile screen. */
export interface AssistantProfile {
  id: string;
  firstName: string;
  secondName: string | null;
  firstSurname: string;
  secondSurname: string | null;
  fullName: string;
  photoUrl: string | null;
  position: string;
  description: string;
}

/** Editable profile fields; empty optional values are sent as null. */
export interface AssistantProfileForm {
  firstName: string;
  secondName: string;
  firstSurname: string;
  secondSurname: string;
  position: string;
  description: string;
}
