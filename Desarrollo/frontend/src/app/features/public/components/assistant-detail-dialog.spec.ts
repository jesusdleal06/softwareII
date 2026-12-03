import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Assistant } from '../../../core/models';
import { text } from '../../../shared/testing/dom';
import { AssistantDetailDialog } from './assistant-detail-dialog';

/** One assistant of the landing team, opened from her card. */
function assistant(overrides: Partial<Assistant> = {}): Assistant {
  return {
    id: 'a1',
    name: 'Ana María Rueda',
    position: 'Auxiliar administrativa',
    description: 'Te recibe en recepción y agenda tu cita.',
    initials: 'AM',
    photoUrl: null,
    ...overrides,
  };
}

describe('AssistantDetailDialog', () => {
  afterEach(() => {
    TestBed.resetTestingModule();
  });

  function render(profile: Assistant): ComponentFixture<AssistantDetailDialog> {
    TestBed.configureTestingModule({});
    const fixture = TestBed.createComponent(AssistantDetailDialog);
    fixture.componentRef.setInput('assistant', profile);
    fixture.detectChanges();
    return fixture;
  }

  it('CP-RF11-18: prints the name and the description of the assistant', () => {
    const fixture = render(assistant());
    const body = text(fixture.nativeElement as HTMLElement);

    expect(body).toContain('Ana María Rueda');
    expect(body).toContain('Te recibe en recepción y agenda tu cita.');
  });

  // S5: the sheet prints her own cargo, not a fixed «Auxiliar administrativa».
  it('CP-RF11-18: prints her own position instead of a fixed label', () => {
    const fixture = render(assistant({ position: 'Recepcionista' }));
    const body = text(fixture.nativeElement as HTMLElement);

    expect(body).toContain('Recepcionista');
    expect(body).not.toContain('Auxiliar administrativa');
  });

  it('CP-RF11-18: falls back to the initials plate when she has no photo', () => {
    const fixture = render(assistant());
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('img')).toBeNull();
    expect(text(element)).toContain('AM');
  });

  it('CP-RF11-18: prints the photo when she has one', () => {
    const fixture = render(assistant({ photoUrl: 'https://example.test/ana.jpg' }));
    const image = (fixture.nativeElement as HTMLElement).querySelector('img');

    expect(image?.getAttribute('src')).toBe('https://example.test/ana.jpg');
  });
});
