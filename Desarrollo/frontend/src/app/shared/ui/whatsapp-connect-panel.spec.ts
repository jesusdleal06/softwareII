import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../core/api/api-error';
import { ClinicApi } from '../../core/api/clinic-api';
import type {
  EmbeddedSignupCompletionPayload,
  EmbeddedSignupIntentDto,
  WhatsAppStatusDto,
  WhatsAppTemplatesPayload,
} from '../../core/api/api.types';
import { FacebookSdkLoader } from '../../core/services/facebook-sdk';
import { clickButton, settle, text, typeInto } from '../testing/dom';
import { CONNECT_COPY } from './embedded-signup';
import { WhatsAppConnectPanel } from './whatsapp-connect-panel';

const DISCONNECTED: WhatsAppStatusDto = {
  connected: false,
  origin: null,
  state: 'sin_conexion',
  wabaId: null,
  phoneNumberId: null,
  businessNumber: null,
  reminderTemplate: null,
  confirmationTemplate: null,
  verificationTemplate: null,
  templateLanguage: null,
  connectedAt: null,
};

const CONNECTED: WhatsAppStatusDto = {
  ...DISCONNECTED,
  connected: true,
  origin: 'embedded',
  state: 'conectado',
  wabaId: 'waba-existing',
  phoneNumberId: 'phone-existing',
  businessNumber: '+57 300 000 0000',
  reminderTemplate: 'recordatorio',
  confirmationTemplate: 'confirmacion',
  verificationTemplate: 'verificacion',
  templateLanguage: 'es',
  connectedAt: '2026-12-02T00:00:00Z',
};

const MISSING_TEMPLATES: WhatsAppStatusDto = {
  ...DISCONNECTED,
  connected: true,
  origin: 'embedded',
  state: 'conectado_sin_plantillas',
  wabaId: 'waba-1',
  phoneNumberId: 'phone-1',
};

const INTENT: EmbeddedSignupIntentDto = {
  intentId: 'intent-1',
  state: 'state-1',
  appId: 'app-1',
  configId: 'config-1',
  graphVersion: 'v23.0',
  expiresAt: '2026-12-02T00:10:00Z',
};

class FakeSdk {
  initOptions: Record<string, unknown> | null = null;
  loginOptions: Record<string, unknown> | null = null;
  private callback: ((response: { authResponse?: { code?: string } }) => void) | null = null;

  init(options: Record<string, unknown>): void {
    this.initOptions = options;
  }

  login(
    options: Record<string, unknown>,
    callback: (response: { authResponse?: { code?: string } }) => void,
  ): void {
    this.loginOptions = options;
    this.callback = callback;
  }

  authorize(code: string): void {
    this.callback?.({ authResponse: { code } });
  }
}

class FakeLoader {
  readonly sdk = new FakeSdk();

  async load(): Promise<FakeSdk> {
    return this.sdk;
  }
}

class FakeApi {
  statusValue: WhatsAppStatusDto = DISCONNECTED;

  createWhatsAppSignupIntent = vi.fn(async (): Promise<EmbeddedSignupIntentDto> => INTENT);
  completeWhatsAppSignup = vi.fn(
    async (_payload: EmbeddedSignupCompletionPayload): Promise<WhatsAppStatusDto> =>
      this.completed(),
  );
  clinicWhatsAppStatus = vi.fn(async (): Promise<WhatsAppStatusDto> => this.statusValue);
  createPlatformWhatsAppSignupIntent = vi.fn(
    async (_id: number): Promise<EmbeddedSignupIntentDto> => INTENT,
  );
  completePlatformWhatsAppSignup = vi.fn(
    async (_id: number, _payload: EmbeddedSignupCompletionPayload): Promise<WhatsAppStatusDto> =>
      this.completed(),
  );
  platformWhatsAppStatus = vi.fn(async (_id: number): Promise<WhatsAppStatusDto> => this.statusValue);
  saveClinicWhatsAppTemplates = vi.fn(
    async (payload: WhatsAppTemplatesPayload): Promise<WhatsAppStatusDto> => this.saved(payload),
  );
  savePlatformWhatsAppTemplates = vi.fn(
    async (_id: number, payload: WhatsAppTemplatesPayload): Promise<WhatsAppStatusDto> =>
      this.saved(payload),
  );

  private saved(payload: WhatsAppTemplatesPayload): WhatsAppStatusDto {
    return {
      ...CONNECTED,
      reminderTemplate: payload.reminderTemplate,
      confirmationTemplate: payload.confirmationTemplate,
      verificationTemplate: payload.verificationTemplate,
      templateLanguage: payload.templateLanguage,
    };
  }

  private completed(): WhatsAppStatusDto {
    return {
      ...DISCONNECTED,
      connected: true,
      origin: 'embedded',
      state: 'conectado_sin_plantillas',
      wabaId: 'waba-1',
      phoneNumberId: 'phone-1',
    };
  }
}

describe('WhatsAppConnectPanel', () => {
  let api: FakeApi;
  let loader: FakeLoader;

  beforeEach(async () => {
    api = new FakeApi();
    loader = new FakeLoader();
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({
      imports: [WhatsAppConnectPanel],
      providers: [
        { provide: ClinicApi, useValue: api },
        { provide: FacebookSdkLoader, useValue: loader },
      ],
    }).compileComponents();
  });

  async function open(
    options: {
      mode?: 'clinic' | 'platform';
      clinicId?: number;
      initialStatus?: WhatsAppStatusDto | null;
    } = {},
  ): Promise<ComponentFixture<WhatsAppConnectPanel>> {
    const fixture = TestBed.createComponent(WhatsAppConnectPanel);
    if (options.mode) fixture.componentRef.setInput('mode', options.mode);
    if (options.clinicId !== undefined) fixture.componentRef.setInput('clinicId', options.clinicId);
    if (options.initialStatus !== undefined) {
      fixture.componentRef.setInput('initialStatus', options.initialStatus);
    }
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();
    return fixture;
  }

  function el(fixture: ComponentFixture<WhatsAppConnectPanel>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function byId<T extends HTMLElement = HTMLElement>(
    fixture: ComponentFixture<WhatsAppConnectPanel>,
    id: string,
  ): T {
    const found = el(fixture).querySelector<T>('#' + id);
    if (!found) throw new Error('No element #' + id);
    return found;
  }

  async function startSignup(fixture: ComponentFixture<WhatsAppConnectPanel>): Promise<void> {
    clickButton(el(fixture), CONNECT_COPY.button);
    await settle();
    fixture.detectChanges();
  }

  function finishInMeta(fixture: ComponentFixture<WhatsAppConnectPanel>): void {
    window.dispatchEvent(
      new MessageEvent('message', {
        origin: 'https://www.facebook.com',
        data: {
          type: 'WA_EMBEDDED_SIGNUP',
          event: 'FINISH',
          waba_id: 'waba-1',
          phone_number_id: 'phone-1',
          business_id: 'business-1',
        },
      }),
    );
    fixture.detectChanges();
    loader.sdk.authorize('code-1');
    fixture.detectChanges();
  }

  it('CP-RF14-32: shows the cancel copy after cancelling in the Meta window', async () => {
    const fixture = await open({ initialStatus: DISCONNECTED });
    await startSignup(fixture);

    window.dispatchEvent(
      new MessageEvent('message', {
        origin: 'https://www.facebook.com',
        data: { type: 'WA_EMBEDDED_SIGNUP', event: 'CANCEL' },
      }),
    );
    fixture.detectChanges();

    expect(text(el(fixture))).toContain(
      'Cancelaste la conexión con Meta. Puedes intentarlo de nuevo cuando quieras.',
    );
  });

  it('S5 §4: ignores signup messages whose origin is not Facebook', async () => {
    const fixture = await open({ initialStatus: DISCONNECTED });
    await startSignup(fixture);

    window.dispatchEvent(
      new MessageEvent('message', {
        origin: 'https://evil.example',
        data: { type: 'WA_EMBEDDED_SIGNUP', event: 'CANCEL' },
      }),
    );
    fixture.detectChanges();

    expect(text(el(fixture))).not.toContain('Cancelaste la conexión con Meta');
    expect(text(el(fixture))).toContain(CONNECT_COPY.esperando);
  });

  it('S5 §4: starts Embedded Signup v4 with the intent config id', async () => {
    const fixture = await open({ initialStatus: DISCONNECTED });
    await startSignup(fixture);

    expect(api.createWhatsAppSignupIntent).toHaveBeenCalledTimes(1);
    expect(loader.sdk.initOptions).toEqual({
      appId: 'app-1',
      version: 'v23.0',
      xfbml: false,
      cookie: false,
    });
    expect(loader.sdk.loginOptions).toEqual({
      config_id: 'config-1',
      response_type: 'code',
      override_default_response_type: true,
      extras: { version: 'v4', setup: {} },
    });
    expect(text(el(fixture))).toContain(CONNECT_COPY.esperando);
  });

  it('S5 §5.7: asks for a six-digit PIN after FINISH and the authorization code', async () => {
    const fixture = await open({ initialStatus: DISCONNECTED });
    await startSignup(fixture);
    finishInMeta(fixture);

    expect(byId(fixture, 'whatsapp-pin')).toBeTruthy();
    expect(text(el(fixture))).toContain('PIN de 6 dígitos');
  });

  it('S5 §5.7: blocks completion when the PIN is not six digits', async () => {
    const fixture = await open({ initialStatus: DISCONNECTED });
    await startSignup(fixture);
    finishInMeta(fixture);

    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-pin'), '123');
    fixture.detectChanges();
    byId<HTMLButtonElement>(fixture, 'whatsapp-pin-enviar').click();
    fixture.detectChanges();
    await settle();

    expect(text(el(fixture))).toContain('El PIN debe tener 6 dígitos.');
    expect(api.completeWhatsAppSignup).not.toHaveBeenCalled();
  });

  it('S5 §6.2: completes the connection and shows the missing-templates state', async () => {
    const fixture = await open({ initialStatus: DISCONNECTED });
    const emitted: WhatsAppStatusDto[] = [];
    fixture.componentInstance.statusChange.subscribe((status) => emitted.push(status));
    await startSignup(fixture);
    finishInMeta(fixture);

    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-pin'), '123456');
    fixture.detectChanges();
    byId<HTMLButtonElement>(fixture, 'whatsapp-pin-enviar').click();
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();

    expect(api.completeWhatsAppSignup).toHaveBeenCalledWith({
      intentId: 'intent-1',
      state: 'state-1',
      code: 'code-1',
      wabaId: 'waba-1',
      phoneNumberId: 'phone-1',
      businessId: 'business-1',
      pin: '123456',
    });
    expect(text(el(fixture))).toContain(CONNECT_COPY.conectadoSinPlantillas);
    expect(emitted.at(-1)?.state).toBe('conectado_sin_plantillas');
  });

  it('S2 §D13: asks for confirmation before replacing an existing connection', async () => {
    const fixture = await open({ initialStatus: CONNECTED });
    expect(text(el(fixture))).toContain(CONNECT_COPY.conectado);

    clickButton(el(fixture), CONNECT_COPY.button);
    fixture.detectChanges();

    expect(text(el(fixture))).toContain('Ya hay un WhatsApp conectado.');
    expect(api.createWhatsAppSignupIntent).not.toHaveBeenCalled();

    byId<HTMLButtonElement>(fixture, 'whatsapp-reemplazar').click();
    await settle();
    fixture.detectChanges();

    expect(api.createWhatsAppSignupIntent).toHaveBeenCalledTimes(1);
  });

  it('S2 §D12: shows the unavailable message and keeps the manual path', async () => {
    api.createWhatsAppSignupIntent.mockRejectedValueOnce(
      new ApiError(503, 'WHATSAPP_SIGNUP_UNAVAILABLE', CONNECT_COPY.noDisponible),
    );
    const fixture = await open({ initialStatus: DISCONNECTED });
    await startSignup(fixture);

    expect(text(el(fixture))).toContain('La conexión automática con WhatsApp no está disponible.');
    expect(text(el(fixture))).toContain('formulario manual');
  });

  it('S1 §D6: uses the platform endpoints when opened for a clinic id', async () => {
    const fixture = await open({ mode: 'platform', clinicId: 7, initialStatus: null });

    expect(api.platformWhatsAppStatus).toHaveBeenCalledWith(7);
    await startSignup(fixture);

    expect(api.createPlatformWhatsAppSignupIntent).toHaveBeenCalledWith(7);
    expect(api.createWhatsAppSignupIntent).not.toHaveBeenCalled();
  });

  it('S2 §D8: stores the template names without asking for the token', async () => {
    const fixture = await open({ initialStatus: MISSING_TEMPLATES });

    expect(byId<HTMLInputElement>(fixture, 'whatsapp-template-idioma').value).toBe('es');
    expect(el(fixture).querySelector('#whatsapp-pin')).toBeNull();

    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-template-recordatorio'), 'recordatorio');
    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-template-confirmacion'), 'confirmacion');
    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-template-verificacion'), 'verificacion');
    fixture.detectChanges();
    byId<HTMLButtonElement>(fixture, 'whatsapp-plantillas-guardar').click();
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();

    expect(api.saveClinicWhatsAppTemplates).toHaveBeenCalledWith({
      reminderTemplate: 'recordatorio',
      confirmationTemplate: 'confirmacion',
      verificationTemplate: 'verificacion',
      templateLanguage: 'es',
    });
    expect(text(el(fixture))).toContain('Guardamos los nombres de las plantillas.');
    expect(text(el(fixture))).toContain(CONNECT_COPY.conectado);
    expect(text(el(fixture))).not.toContain(CONNECT_COPY.conectadoSinPlantillas);
  });

  it('S2 §D8: the missing-templates notice links to the template form', async () => {
    const fixture = await open({ initialStatus: MISSING_TEMPLATES });

    clickButton(el(fixture), 'Registrar plantillas');
    fixture.detectChanges();

    expect(document.activeElement).toBe(
      byId<HTMLInputElement>(fixture, 'whatsapp-template-recordatorio'),
    );
  });

  it('S2 §D8: saves the template names through the platform endpoint for a clinic', async () => {
    const fixture = await open({
      mode: 'platform',
      clinicId: 7,
      initialStatus: MISSING_TEMPLATES,
    });

    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-template-recordatorio'), 'recordatorio');
    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-template-confirmacion'), 'confirmacion');
    typeInto(byId<HTMLInputElement>(fixture, 'whatsapp-template-verificacion'), 'verificacion');
    fixture.detectChanges();
    byId<HTMLButtonElement>(fixture, 'whatsapp-plantillas-guardar').click();
    fixture.detectChanges();
    await settle();

    expect(api.savePlatformWhatsAppTemplates).toHaveBeenCalledWith(7, {
      reminderTemplate: 'recordatorio',
      confirmationTemplate: 'confirmacion',
      verificationTemplate: 'verificacion',
      templateLanguage: 'es',
    });
    expect(api.saveClinicWhatsAppTemplates).not.toHaveBeenCalled();
  });

  it('S2 §D8: shows the backend detail when the template names are rejected', async () => {
    api.saveClinicWhatsAppTemplates.mockRejectedValueOnce(
      new ApiError(400, 'WHATSAPP_TEMPLATE_INVALID', 'El idioma de la plantilla no es válido.'),
    );
    const fixture = await open({ initialStatus: MISSING_TEMPLATES });

    byId<HTMLButtonElement>(fixture, 'whatsapp-plantillas-guardar').click();
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();

    expect(text(el(fixture))).toContain('El idioma de la plantilla no es válido.');
    expect(byId(fixture, 'whatsapp-plantillas-guardar')).toBeTruthy();
  });
});
