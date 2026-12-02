import { MAX_DESCRIPTION_LENGTH } from './dentist-profile';

/** The four name parts plus the description the assistant publishes. */
export interface AssistantProfileInput {
  firstName: string;
  secondName: string;
  firstSurname: string;
  secondSurname: string;
  description: string;
}

export type AssistantProfileErrors = Partial<Record<'firstName' | 'firstSurname' | 'description', string>>;

/**
 * Client-side rules for the assistant profile form (S2, S4); empty object when valid.
 * The photo rules are the dentist's: `validateDentistPhoto` is reused, never duplicated.
 */
export function validateAssistantProfile(input: AssistantProfileInput): AssistantProfileErrors {
  const errors: AssistantProfileErrors = {};
  if (!(input.firstName ?? '').trim()) {
    errors.firstName = 'El primer nombre es obligatorio.';
  }
  if (!(input.firstSurname ?? '').trim()) {
    errors.firstSurname = 'El primer apellido es obligatorio.';
  }
  if (!input.description.trim()) {
    errors.description = 'La descripción es obligatoria.';
  } else if (input.description.length > MAX_DESCRIPTION_LENGTH) {
    errors.description = 'La descripción no puede superar 500 caracteres.';
  }
  return errors;
}
