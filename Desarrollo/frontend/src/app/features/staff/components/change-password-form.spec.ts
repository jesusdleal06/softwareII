import { TestBed } from '@angular/core/testing';
import { ApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { ChangePasswordForm } from './change-password-form';

it('CP-RF15-07: shows the wrong current password message and allows retry', async () => {
  const changePassword = vi.fn()
    .mockRejectedValueOnce(new ApiError(400, 'INVALID_CURRENT_PASSWORD', 'La contraseña actual no es correcta.'))
    .mockResolvedValueOnce(undefined);
  TestBed.configureTestingModule({ providers: [{ provide: ClinicApi, useValue: { changePassword } }] });
  const fixture = TestBed.createComponent(ChangePasswordForm);
  const root: HTMLElement = fixture.nativeElement;
  fixture.detectChanges();
  for (const [id, value] of [['current-password', 'wrong'], ['new-password', 'new-password'], ['confirm-password', 'new-password']]) {
    const input = root.querySelector<HTMLInputElement>('#' + id)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }
  async function submit() {
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    fixture.detectChanges();
  }
  await submit();
  expect(changePassword).toHaveBeenCalledWith('wrong', 'new-password');
  expect(root.querySelector('[role=alert]')?.textContent).toContain('La contraseña actual no es correcta.');
  await submit();
  expect(root.querySelector('[role=status]')?.textContent).toContain('Actualizamos tu contraseña.');
  expect(root.querySelector<HTMLInputElement>('#new-password')?.value).toBe('');
});
