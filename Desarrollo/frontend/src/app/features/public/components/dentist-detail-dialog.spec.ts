import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Dentist } from '../../../core/models';
import { text } from '../../../shared/testing/dom';
import { DentistDetailDialog } from './dentist-detail-dialog';

/** One dentist of the landing team, opened from its card. */
function dentist(overrides: Partial<Dentist> = {}): Dentist {
  return {
    id: 'd1',
    name: 'Dra. Laura Villamizar',
    specialty: 'Ortodoncia',
    description: 'Brackets y alineadores para niños y adultos.',
    initials: 'LV',
    photoUrl: null,
    ...overrides,
  };
}

describe('DentistDetailDialog', () => {
  afterEach(() => {
    TestBed.resetTestingModule();
  });

  function render(profile: Dentist): ComponentFixture<DentistDetailDialog> {
    TestBed.configureTestingModule({});
    const fixture = TestBed.createComponent(DentistDetailDialog);
    fixture.componentRef.setInput('dentist', profile);
    fixture.detectChanges();
    return fixture;
  }

  /** How many times `value` is read in the dialog, whitespace normalised. */
  function occurrences(fixture: ComponentFixture<DentistDetailDialog>, value: string): number {
    return text(fixture.nativeElement as HTMLElement).split(value).length - 1;
  }

  it('prints the description when it says more than the specialty', () => {
    const fixture = render(dentist());

    expect(occurrences(fixture, 'Ortodoncia')).toBe(1);
    expect(text(fixture.nativeElement as HTMLElement)).toContain(
      'Brackets y alineadores para niños y adultos.',
    );
  });

  // The landing card already skips the description when it repeats the specialty; the
  // dialog used to print «Ortodoncia» twice for the same dentist.
  it('prints the specialty once when the description repeats it', () => {
    const fixture = render(
      dentist({ specialty: 'Ortodoncia', description: 'Ortodoncia' }),
    );

    expect(occurrences(fixture, 'Ortodoncia')).toBe(1);
  });
});
