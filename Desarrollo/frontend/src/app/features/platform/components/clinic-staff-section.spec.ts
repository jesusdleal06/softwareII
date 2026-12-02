import { TestBed } from '@angular/core/testing';
import { ClinicApi } from '../../../core/api/clinic-api';
import { ClinicStaffSection } from './clinic-staff-section';

it('CP-RF15-09: displays the temporary password once and can copy it', async () => {
  const platformStaff = vi.fn().mockResolvedValue([
    { id: 7, name: 'Test Assistant', email: 'staff@example.test', active: true, role: 'AUXILIAR' },
  ]);
  const resetStaffPassword = vi.fn().mockResolvedValue({ temporaryPassword: 'temporary-example' });
  const writeText = vi.fn().mockResolvedValue(undefined);
  vi.stubGlobal('navigator', { ...navigator, clipboard: { writeText } });
  try {
    TestBed.configureTestingModule({ providers: [{ provide: ClinicApi, useValue: { platformStaff, resetStaffPassword } }] });
    const fixture = TestBed.createComponent(ClinicStaffSection);
    fixture.componentRef.setInput('clinicId', 3);
    const root: HTMLElement = fixture.nativeElement;
    fixture.detectChanges();
    async function click(label: string) {
      [...root.querySelectorAll('button')].find(button => button.textContent?.trim() === label)!.click();
      await fixture.whenStable();
      fixture.detectChanges();
    }
    await fixture.whenStable();
    fixture.detectChanges();
    expect(platformStaff).toHaveBeenCalledWith(3);
    expect(root.textContent).toContain('staff@example.test');
    await click('Restablecer contraseña');
    expect(resetStaffPassword).not.toHaveBeenCalled();
    await click('Confirmar restablecimiento');
    expect(resetStaffPassword).toHaveBeenCalledWith(3, 7);
    expect(root.textContent).toContain('temporary-example');
    await click('Copiar contraseña');
    expect(writeText).toHaveBeenCalledWith('temporary-example');
    await click('Cerrar');
    expect(root.textContent).not.toContain('temporary-example');
  } finally {
    vi.unstubAllGlobals();
  }
});
