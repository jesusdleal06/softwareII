import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ApiError } from '../../../core/api/api-error';
import { AssistantProfile } from '../../../core/models';
import { ASSISTANT_SESSION } from '../../../shared/testing/session';
import { createFakeStore, FakeStore, provideFakeStore } from '../../../shared/testing/fake-store';
import { settle, text } from '../../../shared/testing/dom';
import { AssistantProfilePage } from './assistant-profile-page';

const PROFILE: AssistantProfile = {
  id: 'a1',
  firstName: 'Ana',
  secondName: 'María',
  firstSurname: 'Rueda',
  secondSurname: null,
  fullName: 'Ana María Rueda',
  photoUrl: 'https://example.test/ana.jpg',
  position: 'Auxiliar administrativa',
  description: 'Acompaña a los pacientes en recepción y agenda sus citas.',
};

function photo(type: string, size: number): File {
  const file = new File(['x'], 'foto.bin', { type });
  Object.defineProperty(file, 'size', { value: size });
  return file;
}

describe('AssistantProfilePage', () => {
  let fixture: ComponentFixture<AssistantProfilePage>;
  let store: FakeStore;

  beforeEach(async () => {
    store = createFakeStore({ session: ASSISTANT_SESSION });
    store.assistantProfile.mockResolvedValue(PROFILE);
    TestBed.configureTestingModule({ providers: [provideFakeStore(store)] });
  });

  async function render(): Promise<HTMLElement> {
    fixture = TestBed.createComponent(AssistantProfilePage);
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function field(el: HTMLElement, id: string): HTMLInputElement {
    return el.querySelector(`#${id}`) as HTMLInputElement;
  }

  function setValue(el: HTMLElement, id: string, value: string): void {
    const control = el.querySelector(`#${id}`) as HTMLInputElement | HTMLTextAreaElement;
    control.value = value;
    control.dispatchEvent(new Event('input', { bubbles: true }));
    fixture.detectChanges();
  }

  function choosePhoto(el: HTMLElement, file: File): void {
    const picker = field(el, 'perfil-foto');
    Object.defineProperty(picker, 'files', { value: [file], configurable: true });
    picker.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();
  }

  function submit(el: HTMLElement): void {
    (el.querySelector('form') as HTMLFormElement).dispatchEvent(
      new Event('submit', { bubbles: true, cancelable: true }),
    );
    fixture.detectChanges();
  }

  it('loads the signed-in assistant profile into the form, without titles or specialty', async () => {
    const el = await render();
    expect(field(el, 'perfil-primer-nombre').value).toBe('Ana');
    expect(field(el, 'perfil-segundo-nombre').value).toBe('María');
    expect(field(el, 'perfil-primer-apellido').value).toBe('Rueda');
    expect(field(el, 'perfil-segundo-apellido').value).toBe('');
    // S4: her own position loads into the «Cargo» field.
    expect(field(el, 'perfil-cargo').value).toBe(PROFILE.position);
    expect((el.querySelector('#perfil-descripcion') as HTMLTextAreaElement).value).toBe(
      PROFILE.description,
    );
    expect(el.querySelector('img')?.getAttribute('src')).toBe(PROFILE.photoUrl);
    // S2: the assistant has no academic titles nor specialty.
    expect(el.querySelector('#perfil-titulo-0')).toBeNull();
    expect(text(el)).not.toContain('Título académico');
  });

  it('CP-RF11-14: blocks saving without a first name', async () => {
    const el = await render();
    setValue(el, 'perfil-primer-nombre', '   ');
    submit(el);
    await settle();
    expect(text(el)).toContain('El primer nombre es obligatorio.');
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
  });

  it('CP-RF11-14: blocks saving without a first surname', async () => {
    const el = await render();
    setValue(el, 'perfil-primer-apellido', '');
    submit(el);
    await settle();
    expect(text(el)).toContain('El primer apellido es obligatorio.');
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
  });

  it('CP-RF11-14: blocks saving without a description', async () => {
    const el = await render();
    setValue(el, 'perfil-descripcion', '   ');
    submit(el);
    await settle();
    expect(text(el)).toContain('La descripción es obligatoria.');
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
  });

  it('CP-RF11-14: rejects a description over 500 characters', async () => {
    const el = await render();
    setValue(el, 'perfil-descripcion', 'a'.repeat(501));
    submit(el);
    await settle();
    expect(text(el)).toContain('La descripción no puede superar 500 caracteres.');
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
  });

  // S4: the cargo is hers, required, and at most 80 characters.
  it('CP-RF11-14: blocks saving without a cargo', async () => {
    const el = await render();
    setValue(el, 'perfil-cargo', '   ');
    submit(el);
    await settle();
    expect(text(el)).toContain('El cargo es obligatorio.');
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
  });

  it('CP-RF11-14: rejects a cargo over 80 characters', async () => {
    const el = await render();
    setValue(el, 'perfil-cargo', 'a'.repeat(81));
    submit(el);
    await settle();
    expect(text(el)).toContain('El cargo no puede superar 80 caracteres.');
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
  });

  it('CP-RF11-14: saves the profile sending the optional names as null', async () => {
    const el = await render();
    setValue(el, 'perfil-segundo-nombre', '');
    setValue(el, 'perfil-segundo-apellido', '   ');
    submit(el);
    await settle();
    await settle();
    fixture.detectChanges();
    expect(store.saveAssistantProfile).toHaveBeenCalledWith({
      firstName: 'Ana',
      secondName: null,
      firstSurname: 'Rueda',
      secondSurname: null,
      position: PROFILE.position,
      description: PROFILE.description,
    });
    expect(text(el)).toContain('Guardaste los cambios de tu perfil.');
  });

  // S4/S6: the cargo travels in the payload and is published in the live preview.
  it('CP-RF11-19: saves her cargo in the payload and shows it in the preview', async () => {
    const el = await render();
    setValue(el, 'perfil-cargo', 'Recepcionista');
    submit(el);
    await settle();
    await settle();
    fixture.detectChanges();
    expect(store.saveAssistantProfile).toHaveBeenCalledWith({
      firstName: 'Ana',
      secondName: 'María',
      firstSurname: 'Rueda',
      secondSurname: null,
      position: 'Recepcionista',
      description: PROFILE.description,
    });
    const preview = el.querySelector('[aria-labelledby="perfil-vista-previa"]') as HTMLElement;
    expect(text(preview)).toContain('Recepcionista');
  });

  it('keeps the previous photo and explains a failed upload', async () => {
    store.uploadAssistantPhoto.mockRejectedValue(
      new ApiError(502, null, 'No pudimos subir la imagen. Intenta de nuevo.'),
    );
    const el = await render();
    choosePhoto(el, photo('image/jpeg', 1024));
    (Array.from(el.querySelectorAll('button')).find((b) => text(b) === 'Subir foto') as HTMLButtonElement).click();
    await settle();
    fixture.detectChanges();
    expect(text(el)).toContain('No pudimos subir la imagen. Intenta de nuevo.');
    expect(el.querySelector('img')?.getAttribute('src')).toBe(PROFILE.photoUrl);
  });

  it('CP-RF11-13: Guardar cambios sube la foto elegida antes de guardar, sin perderla', async () => {
    store.uploadAssistantPhoto.mockResolvedValue({
      ...PROFILE,
      photoUrl: 'https://example.test/elegida.jpg',
    });
    // The real API returns the stored photo in the save response, as curl proved.
    store.saveAssistantProfile.mockResolvedValue({
      ...PROFILE,
      photoUrl: 'https://example.test/elegida.jpg',
    });
    const el = await render();
    choosePhoto(el, photo('image/jpeg', 1024));
    submit(el);
    await settle();
    await settle();
    fixture.detectChanges();
    expect(store.uploadAssistantPhoto).toHaveBeenCalledTimes(1);
    expect(store.saveAssistantProfile).toHaveBeenCalledTimes(1);
    expect(el.querySelector('img')?.getAttribute('src')).toBe('https://example.test/elegida.jpg');
    expect(text(el)).toContain('Guardaste los cambios de tu perfil.');
  });

  it('CP-RF11-13: si la foto elegida falla al subir, no guarda el resto ni pinta la foto', async () => {
    store.uploadAssistantPhoto.mockRejectedValue(
      new ApiError(502, null, 'No pudimos subir la imagen. Intenta de nuevo.'),
    );
    const el = await render();
    choosePhoto(el, photo('image/jpeg', 1024));
    submit(el);
    await settle();
    await settle();
    fixture.detectChanges();
    expect(store.saveAssistantProfile).not.toHaveBeenCalled();
    expect(text(el)).toContain('No pudimos subir la imagen. Intenta de nuevo.');
    expect(el.querySelector('img')?.getAttribute('src')).toBe(PROFILE.photoUrl);
  });

  it('CP-RF11-13: uploading the photo keeps the fields she is still editing', async () => {
    store.uploadAssistantPhoto.mockResolvedValue({
      ...PROFILE,
      photoUrl: 'https://example.test/nueva.jpg',
    });
    const el = await render();
    setValue(el, 'perfil-primer-apellido', 'Muelitas');
    setValue(el, 'perfil-descripcion', 'Auxiliar de Doctor Muelitas.');
    choosePhoto(el, photo('image/jpeg', 1024));
    (Array.from(el.querySelectorAll('button')).find((b) => text(b) === 'Subir foto') as HTMLButtonElement).click();
    await settle();
    fixture.detectChanges();

    expect(field(el, 'perfil-primer-apellido').value).toBe('Muelitas');
    expect((el.querySelector('#perfil-descripcion') as HTMLTextAreaElement).value).toBe(
      'Auxiliar de Doctor Muelitas.',
    );
    expect(el.querySelector('img')?.getAttribute('src')).toBe('https://example.test/nueva.jpg');
    expect(text(el)).toContain('Actualizaste tu foto de perfil.');
  });

  it('shows a server 400 message under its field', async () => {
    store.saveAssistantProfile.mockRejectedValue(
      new ApiError(400, null, 'La descripción no puede superar 500 caracteres.'),
    );
    const el = await render();
    submit(el);
    await settle();
    fixture.detectChanges();
    expect(text(el.querySelector('#perfil-descripcion-error') as HTMLElement)).toContain(
      'La descripción no puede superar 500 caracteres.',
    );
  });

  it('shows a server 400 for the cargo under the cargo field', async () => {
    store.saveAssistantProfile.mockRejectedValue(new ApiError(400, null, 'El cargo es obligatorio.'));
    const el = await render();
    submit(el);
    await settle();
    fixture.detectChanges();
    expect(text(el.querySelector('#perfil-cargo-error') as HTMLElement)).toContain(
      'El cargo es obligatorio.',
    );
  });
});
