import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DENTISTS } from '../../../shared/testing/fake-store';
import { DentistMultiSelect } from './dentist-multi-select';

function trigger(root: HTMLElement): HTMLButtonElement {
  return root.querySelector<HTMLButtonElement>('button[aria-haspopup="listbox"]') as HTMLButtonElement;
}

function options(root: HTMLElement): HTMLButtonElement[] {
  return Array.from(root.querySelectorAll<HTMLButtonElement>('[role="option"]'));
}

describe('DentistMultiSelect', () => {
  let fixture: ComponentFixture<DentistMultiSelect>;
  let emitted: (readonly string[])[];

  beforeEach(() => {
    emitted = [];
    TestBed.configureTestingModule({});
  });

  function render(selectedIds: readonly string[] = []): HTMLElement {
    fixture = TestBed.createComponent(DentistMultiSelect);
    fixture.componentRef.setInput('fieldId', 'procedimiento-odontologos');
    fixture.componentRef.setInput('dentists', DENTISTS);
    fixture.componentRef.setInput('selectedIds', selectedIds);
    fixture.componentInstance.selectionChange.subscribe((ids) => emitted.push(ids));
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  /** Opens the panel the way the auxiliary does: a click on the field. */
  function open(root: HTMLElement): void {
    trigger(root).click();
    fixture.detectChanges();
  }

  it('is a field that announces the list and shows the placeholder while empty', () => {
    const root = render();

    expect(trigger(root).getAttribute('aria-haspopup')).toBe('listbox');
    expect(trigger(root).getAttribute('aria-expanded')).toBe('false');
    expect(trigger(root).textContent).toContain('Selecciona los odontólogos');
    expect(root.querySelector('[role="listbox"]')).toBeNull();
  });

  it('CP-RNF02-02: names the field with its label and the text it shows', () => {
    const root = render();
    // axe rule label-content-name-mismatch: the visible summary must be part of the
    // accessible name, so the field is labelled by the legend and by itself.
    expect(trigger(root).getAttribute('aria-labelledby')).toBe(
      'procedimiento-odontologos-label procedimiento-odontologos',
    );
  });

  it('opens a list with every dentist and a check on the marked ones', () => {
    const root = render(['d1']);
    open(root);

    const listbox = root.querySelector('[role="listbox"]');
    expect(listbox?.getAttribute('aria-multiselectable')).toBe('true');
    expect(trigger(root).getAttribute('aria-expanded')).toBe('true');
    expect(options(root)).toHaveLength(3);
    expect(options(root)[0].getAttribute('aria-selected')).toBe('true');
    expect(options(root)[0].querySelector('svg')).not.toBeNull();
    expect(options(root)[1].getAttribute('aria-selected')).toBe('false');
    expect(options(root)[1].querySelector('svg')).toBeNull();
  });

  it('marks several doctors without closing the list', () => {
    const root = render();
    open(root);

    options(root)[2].click();
    expect(emitted.at(-1)).toEqual(['d3']);
    fixture.componentRef.setInput('selectedIds', emitted.at(-1));
    fixture.detectChanges();

    options(root)[0].click();
    expect(emitted.at(-1)).toEqual(['d3', 'd1']);
    fixture.componentRef.setInput('selectedIds', emitted.at(-1));
    fixture.detectChanges();

    // The panel is still open, and both doctors stay marked.
    expect(root.querySelector('[role="listbox"]')).not.toBeNull();
    expect(options(root)[0].getAttribute('aria-selected')).toBe('true');
    expect(options(root)[2].getAttribute('aria-selected')).toBe('true');
  });

  it('unmarks a doctor that is clicked again', () => {
    const root = render(['d1', 'd2']);
    open(root);

    options(root)[0].click();
    expect(emitted.at(-1)).toEqual(['d2']);
  });

  it('summarises the selection in the field', () => {
    const one = render(['d1']);
    expect(trigger(one).textContent).toContain('Dra. Laura Villamizar');

    fixture.destroy();
    const two = render(['d1', 'd2']);
    expect(trigger(two).textContent).toContain('2 odontólogos seleccionados');
  });

  it('moves the focus with the arrows and closes with Escape', () => {
    const root = render();
    open(root);

    options(root)[0].focus();
    options(root)[0].dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown', bubbles: true }));
    expect(document.activeElement).toBe(options(root)[1]);

    options(root)[1].dispatchEvent(new KeyboardEvent('keydown', { key: 'End', bubbles: true }));
    expect(document.activeElement).toBe(options(root)[2]);

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();
    expect(root.querySelector('[role="listbox"]')).toBeNull();
    expect(document.activeElement).toBe(trigger(root));
  });

  it('closes with a click outside the field', () => {
    const root = render();
    open(root);

    document.dispatchEvent(new Event('pointerdown', { bubbles: true }));
    fixture.detectChanges();
    expect(root.querySelector('[role="listbox"]')).toBeNull();
  });

  it('says when the clinic has no active dentists', () => {
    fixture = TestBed.createComponent(DentistMultiSelect);
    fixture.componentRef.setInput('fieldId', 'procedimiento-odontologos');
    fixture.componentRef.setInput('dentists', []);
    fixture.componentRef.setInput('selectedIds', []);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    open(root);
    expect(root.querySelector('[role="listbox"]')?.textContent).toContain(
      'No hay odontólogos activos disponibles.',
    );
  });
});
