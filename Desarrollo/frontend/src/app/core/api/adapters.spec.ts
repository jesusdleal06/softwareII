import { mapAssistant, mapAssistantProfile, mapDentistProfile } from './adapters';
import { AssistantProfileDto, DentistProfileDto } from './api.types';

describe('mapDentistProfile', () => {
  // Dentists that existed before migration V5 have no description, titles or photo yet;
  // the profile page counts the description's characters, so it must never get null.
  const MIGRATED: DentistProfileDto = {
    id: 1,
    firstName: 'Laura',
    secondName: null,
    firstSurname: 'Villamizar',
    secondSurname: null,
    fullName: 'Laura Villamizar',
    specialty: 'Odontología general',
    photoUrl: null,
    academicTitles: null,
    description: null,
  };

  it('maps a dentist migrated without description or titles to empty values', () => {
    const profile = mapDentistProfile(MIGRATED);
    expect(profile.description).toBe('');
    expect(profile.academicTitles).toEqual([]);
    expect(profile.photoUrl).toBeNull();
    expect(profile.fullName).toBe('Laura Villamizar');
  });

  it('keeps a complete profile as sent by the API', () => {
    const profile = mapDentistProfile({
      ...MIGRATED,
      academicTitles: ['Ortodoncia'],
      description: 'Odontóloga especialista en ortodoncia.',
    });
    expect(profile.description).toBe('Odontóloga especialista en ortodoncia.');
    expect(profile.academicTitles).toEqual(['Ortodoncia']);
  });

  it('maps a single-token legacy name with null first name and surname to empty strings', () => {
    // "Ana" migrated from a single-token legacy name: the API sends null for both.
    const profile = mapDentistProfile({ ...MIGRATED, firstName: null, firstSurname: null });
    expect(profile.firstName).toBe('');
    expect(profile.firstSurname).toBe('');
    expect(profile.fullName).toBe('Laura Villamizar');
  });
});

describe('mapAssistant', () => {
  const ASSISTANT = {
    id: 4,
    name: 'Ana María Rueda',
    position: 'Recepcionista',
    photoUrl: null,
    description: null,
  };

  it('maps the public card with the initials of the name and no photo', () => {
    expect(mapAssistant(ASSISTANT)).toEqual({
      id: '4',
      name: 'Ana María Rueda',
      position: 'Recepcionista',
      description: '',
      initials: 'AM',
      photoUrl: null,
    });
  });

  // S3: an older payload has no `position`; the card must still show a cargo.
  it('falls back to «Auxiliar administrativa» when the payload has no position', () => {
    expect(mapAssistant({ ...ASSISTANT, position: undefined }).position).toBe(
      'Auxiliar administrativa',
    );
  });

  it('keeps the photo and the description of a complete card', () => {
    const assistant = mapAssistant({
      ...ASSISTANT,
      photoUrl: 'https://example.test/ana.jpg',
      description: 'Te recibe en recepción.',
    });
    expect(assistant.photoUrl).toBe('https://example.test/ana.jpg');
    expect(assistant.description).toBe('Te recibe en recepción.');
  });
});

describe('mapAssistantProfile', () => {
  const MIGRATED: AssistantProfileDto = {
    id: 4,
    firstName: 'Ana',
    secondName: null,
    firstSurname: 'Rueda',
    secondSurname: null,
    fullName: 'Ana Rueda',
    photoUrl: null,
    position: 'Auxiliar administrativa',
    description: null,
  };

  it('maps a profile migrated without description to an empty value', () => {
    const profile = mapAssistantProfile(MIGRATED);
    expect(profile.description).toBe('');
    expect(profile.photoUrl).toBeNull();
    expect(profile.fullName).toBe('Ana Rueda');
    expect(profile.position).toBe('Auxiliar administrativa');
  });

  it('falls back to «Auxiliar administrativa» when the profile has no position', () => {
    expect(mapAssistantProfile({ ...MIGRATED, position: undefined }).position).toBe(
      'Auxiliar administrativa',
    );
  });

  it('maps a single-token legacy name with null first name and surname to empty strings', () => {
    const profile = mapAssistantProfile({ ...MIGRATED, firstName: null, firstSurname: null });
    expect(profile.firstName).toBe('');
    expect(profile.firstSurname).toBe('');
  });
});
