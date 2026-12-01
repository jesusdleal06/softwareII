import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';
import { routes } from '../../../app.routes';
import { ApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { EmailVerificationDto } from '../../../core/api/api.types';
import { provideFakeClinicConfig } from '../../../shared/testing/clinic-config.fixture';
import { getByText, settle, text } from '../../../shared/testing/dom';

// Eager import so the lazy route resolves at once: the first load of the icon bundle is
// slower than the timeout of the first case.
import './verify-email-page';

/** The confirmation endpoint as the page uses it; every call is kept by the spec. */
type FakeApi = {
  verifyEmail: ReturnType<typeof vi.fn>;
};

const EXPIRED_MESSAGE = 'El enlace de verificación venció o ya se usó. Solicita uno nuevo.';

describe('VerifyEmailPage', () => {
  let api: FakeApi;

  beforeEach(() => {
    api = {
      verifyEmail: vi.fn(
        async (): Promise<EmailVerificationDto> => ({ email: 'auxiliar@nueva.test', verified: true }),
      ),
    };
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        { provide: ClinicApi, useValue: api },
        provideFakeClinicConfig(),
      ],
    });
  });

  /** Opens a URL of the real route table, so the route, its title and its binding are exercised. */
  async function open(url: string): Promise<HTMLElement> {
    const harness = await RouterTestingHarness.create(url);
    await settle();
    harness.detectChanges();
    return harness.routeNativeElement as HTMLElement;
  }

  it('confirms the address with the token of the URL and offers the login', async () => {
    const el = await open('/verificar-correo?token=abc123');

    expect(api.verifyEmail).toHaveBeenCalledWith('abc123');
    expect(text(el)).toContain('Tu correo quedó verificado. Ya puedes ingresar.');
    expect(getByText(el, 'a', 'Ingresar').getAttribute('href')).toBe('/ingreso');
  });

  it('shows the message of the API for an expired or already used link', async () => {
    api.verifyEmail.mockRejectedValueOnce(
      new ApiError(400, 'INVALID_EMAIL_VERIFICATION_TOKEN', EXPIRED_MESSAGE),
    );

    const el = await open('/verificar-correo?token=usado');

    expect(api.verifyEmail).toHaveBeenCalledWith('usado');
    expect(text(el)).toContain(EXPIRED_MESSAGE);
    expect(getByText(el, 'a', 'Ir a ingreso').getAttribute('href')).toBe('/ingreso');
  });

  it('shows the error of a link without a token without calling the API', async () => {
    const el = await open('/verificar-correo');

    expect(api.verifyEmail).not.toHaveBeenCalled();
    expect(text(el)).toContain('El enlace no trae el token de verificación.');
  });

  it('ignores a blank token and never calls the API with it', async () => {
    const el = await open('/verificar-correo?token=%20%20');

    expect(api.verifyEmail).not.toHaveBeenCalled();
    expect(text(el)).toContain('El enlace no trae el token de verificación.');
  });
});
