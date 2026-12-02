import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { ApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { PasswordRecoveryPage } from './password-recovery-page';

const generic = 'Si el correo está registrado, te enviamos un enlace para restablecer la contraseña.';
const expired = 'El enlace para restablecer la contraseña venció o ya se usó. Solicita uno nuevo.';

function open(mode: 'forgot' | 'reset') {
  const api = {
    forgotPassword: vi.fn().mockResolvedValue({ message: generic }),
    resetPassword: vi.fn().mockResolvedValue(undefined),
  };
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: ClinicApi, useValue: api },
      { provide: ActivatedRoute, useValue: { snapshot: {
        data: { mode }, queryParamMap: convertToParamMap({ token: 'fake-reset-token' }),
      } } },
    ],
  });
  const fixture = TestBed.createComponent(PasswordRecoveryPage);
  const root: HTMLElement = fixture.nativeElement;
  fixture.detectChanges();
  return {
    api, root,
    fill(id: string, value: string) {
      const input = root.querySelector<HTMLInputElement>('#' + id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    },
    async submit() {
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
      fixture.detectChanges();
    },
  };
}

describe('PasswordRecoveryPage', () => {
  it.each(['staff@example.test', 'missing@example.test'])('CP-RF15-02: shows the same message for %s', async (email) => {
    const page = open('forgot');
    page.fill('recovery-email', email);
    await page.submit();
    expect(page.api.forgotPassword).toHaveBeenCalledWith(email);
    expect(page.root.querySelector('[role=status]')?.textContent).toContain(generic);
  });

  it('CP-RF15-06: rejects a short password without spending the token', async () => {
    const page = open('reset');
    page.fill('new-password', 'short');
    page.fill('confirm-password', 'short');
    await page.submit();
    expect(page.root.textContent).toContain('La contraseña debe tener al menos 8 caracteres.');
    expect(page.api.resetPassword).not.toHaveBeenCalled();
  });

  it('CP-RF15-03: shows a login link after reset', async () => {
    const page = open('reset');
    page.fill('new-password', 'new-test-password');
    page.fill('confirm-password', 'new-test-password');
    await page.submit();
    expect(page.api.resetPassword).toHaveBeenCalledWith('fake-reset-token', 'new-test-password');
    expect(page.root.querySelector('[role=status]')?.textContent).toContain('Actualizamos tu contraseña.');
    expect(page.root.querySelector('a[href="/ingreso"]')).not.toBeNull();
  });

  it('CP-RF15-04: presents the server error for an expired link', async () => {
    const page = open('reset');
    page.api.resetPassword.mockRejectedValue(new ApiError(400, 'INVALID_PASSWORD_RESET_TOKEN', expired));
    page.fill('new-password', 'new-test-password');
    page.fill('confirm-password', 'new-test-password');
    await page.submit();
    expect(page.root.querySelector('[role=alert]')?.textContent).toContain(expired);
  });
});
