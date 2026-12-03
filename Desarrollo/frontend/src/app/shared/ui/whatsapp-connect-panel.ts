import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  inject,
  input,
  OnDestroy,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { ApiError } from '../../core/api/api-error';
import { ClinicApi } from '../../core/api/clinic-api';
import type {
  EmbeddedSignupCompletionPayload,
  EmbeddedSignupIntentDto,
  WhatsAppStatusDto,
  WhatsAppTemplatesPayload,
} from '../../core/api/api.types';
import { FacebookSdk, FacebookSdkLoader } from '../../core/services/facebook-sdk';
import { AlertMessage } from './alert-message';
import { BigButton } from './big-button';
import {
  CONNECT_COPY,
  isFacebookOrigin,
  statusPhase,
  validatePin,
  WhatsAppPanelPhase,
} from './embedded-signup';
import { TextField } from './field';

interface SignupFinish {
  wabaId: string;
  phoneNumberId: string;
  businessId: string | null;
}

/** The API stores absent template names as `null`, not as an empty string. */
function blankToNull(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

interface EmbeddedSignupMessage {
  type?: string;
  event?: string;
  waba_id?: string;
  phone_number_id?: string;
  business_id?: string;
}

/**
 * Connects a clinic WhatsApp through Meta Embedded Signup (spec §6). It is used by the
 * platform clinics card and by the clinic staff area, so it picks its endpoint from
 * `mode`: the clinic route takes the tenant from the JWT, the platform route from
 * `clinicId`. The manual credential form is untouched and remains the fallback.
 */
@Component({
  selector: 'app-whatsapp-connect-panel',
  imports: [TextField, BigButton, AlertMessage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <section class="flex flex-col gap-4 border-t border-border pt-4">
      <header class="flex flex-col gap-1">
        <h2 class="text-lg font-semibold text-foreground">Conexión automática con WhatsApp</h2>
        <p class="text-sm text-muted-foreground">
          Conecta el número de la clínica con la ventana de Meta. La conexión manual sigue
          disponible.
        </p>
      </header>

      @switch (phase()) {
        @case ('sin_conexion') {
          <p class="text-sm text-foreground">{{ copy.sinConexion }}</p>
        }
        @case ('conectado') {
          <p class="text-sm text-foreground">
            {{ copy.conectado }}@if (status()?.businessNumber) {
              <span> · {{ status()?.businessNumber }}</span>
            }
          </p>
        }
        @case ('conectado_sin_plantillas') {
          <p class="text-sm text-foreground">
            {{ copy.conectadoSinPlantillas }}
            <button
              type="button"
              id="whatsapp-plantillas-ir"
              class="font-medium text-primary underline underline-offset-2"
              (click)="focusTemplates()"
            >
              {{ copy.templatesLink }}
            </button>
          </p>
        }
        @case ('desconectado') {
          <p class="text-sm text-foreground">{{ copy.desconectado }}</p>
        }
        @case ('restringido') {
          <p class="text-sm text-foreground">{{ copy.restringido }}</p>
        }
        @case ('creando_intencion') {
          <p class="text-sm text-muted-foreground">{{ copy.preparando }}</p>
        }
        @case ('esperando_meta') {
          <p class="text-sm text-foreground">{{ copy.esperando }}</p>
        }
        @case ('validando') {
          <p class="text-sm text-foreground">{{ copy.validando }}</p>
        }
        @case ('cancelado') {
          <p appAlertMessage>{{ copy.cancelado }}</p>
        }
        @case ('error') {
          <p appAlertMessage>{{ errorMessage() ?? copy.error }}</p>
          <p class="text-sm text-muted-foreground">{{ copy.manualFallback }}</p>
        }
      }

      @if (showTemplateForm()) {
        <div class="flex flex-col gap-3 rounded-lg border border-border bg-muted/40 p-3">
          <div class="flex flex-col gap-1">
            <h3 class="text-sm font-semibold text-foreground">{{ copy.templatesTitle }}</h3>
            <p class="text-xs text-muted-foreground">{{ copy.templatesHint }}</p>
          </div>
          <app-text-field
            fieldId="whatsapp-template-recordatorio"
            [label]="copy.reminderTemplateLabel"
            [value]="reminderTemplate()"
            (valueChange)="reminderTemplate.set($event)"
          />
          <app-text-field
            fieldId="whatsapp-template-confirmacion"
            [label]="copy.confirmationTemplateLabel"
            [value]="confirmationTemplate()"
            (valueChange)="confirmationTemplate.set($event)"
          />
          <app-text-field
            fieldId="whatsapp-template-verificacion"
            [label]="copy.verificationTemplateLabel"
            [value]="verificationTemplate()"
            (valueChange)="verificationTemplate.set($event)"
          />
          <app-text-field
            fieldId="whatsapp-template-idioma"
            [label]="copy.templateLanguageLabel"
            [value]="templateLanguage()"
            (valueChange)="templateLanguage.set($event)"
          />
          @if (templateError()) {
            <p appAlertMessage>{{ templateError() }}</p>
          }
          @if (templateSaved()) {
            <p role="status" class="text-sm font-medium text-foreground">
              {{ copy.templatesSuccess }}
            </p>
          }
          <button
            type="button"
            appBigButton
            id="whatsapp-plantillas-guardar"
            [disabled]="busy()"
            (click)="saveTemplates()"
          >
            {{ copy.templatesSubmit }}
          </button>
        </div>
      }

      @if (confirmingReplace()) {
        <div class="flex flex-col gap-3 rounded-lg border border-border bg-muted/40 p-3">
          <p class="text-sm text-foreground">{{ copy.replaceTitle }}</p>
          <div class="flex flex-wrap gap-2">
            <button
              type="button"
              appBigButton
              id="whatsapp-reemplazar"
              [disabled]="busy()"
              (click)="confirmReplace()"
            >
              {{ copy.replaceConfirm }}
            </button>
            <button
              type="button"
              appBigButton
              variant="secondary"
              id="whatsapp-reemplazar-cancelar"
              [disabled]="busy()"
              (click)="dismissReplace()"
            >
              {{ copy.cancel }}
            </button>
          </div>
        </div>
      }

      @if (showPinForm()) {
        <div class="flex flex-col gap-3">
          <app-text-field
            fieldId="whatsapp-pin"
            [label]="copy.pinLabel"
            [hint]="copy.pinHint"
            [required]="true"
            [maxLength]="6"
            inputMode="numeric"
            autocomplete="off"
            [sanitize]="digitsOnly"
            [value]="pin()"
            [error]="pinError()"
            (valueChange)="onPin($event)"
          />
          <div class="flex flex-wrap gap-2">
            <button
              type="button"
              appBigButton
              id="whatsapp-pin-enviar"
              [disabled]="busy()"
              (click)="submitPin()"
            >
              {{ copy.pinSubmit }}
            </button>
          </div>
        </div>
      }

      @if (!confirmingReplace() && !showPinForm()) {
        @if (inProgress()) {
          <button type="button" appBigButton id="whatsapp-conectar" disabled>
            {{ copy.preparando }}
          </button>
        } @else {
          <button
            type="button"
            appBigButton
            id="whatsapp-conectar"
            [disabled]="busy()"
            (click)="start()"
          >
            {{ copy.button }}
          </button>
        }
      }

      @if (showPrivacyNotice()) {
        <p class="text-xs text-muted-foreground">{{ copy.privacidad }}</p>
      }
    </section>
  `,
})
export class WhatsAppConnectPanel implements OnInit, OnDestroy {
  protected readonly copy = CONNECT_COPY;

  /** `clinic` uses the tenant route; `platform` uses the clinic id route. */
  readonly mode = input<'clinic' | 'platform'>('clinic');
  readonly clinicId = input<number | null>(null);
  /** Status already loaded by the screen; when null the panel loads it itself. */
  readonly initialStatus = input<WhatsAppStatusDto | null>(null);
  readonly statusChange = output<WhatsAppStatusDto>();

  private readonly api = inject(ClinicApi);
  private readonly loader = inject(FacebookSdkLoader);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly status = signal<WhatsAppStatusDto | null>(null);
  protected readonly phase = signal<WhatsAppPanelPhase>('sin_conexion');
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly pin = signal('');
  protected readonly pinError = signal<string | undefined>(undefined);
  protected readonly busy = signal(false);
  protected readonly confirmingReplace = signal(false);
  protected readonly reminderTemplate = signal('');
  protected readonly confirmationTemplate = signal('');
  protected readonly verificationTemplate = signal('');
  protected readonly templateLanguage = signal('es');
  protected readonly templateError = signal<string | null>(null);
  protected readonly templateSaved = signal(false);

  private readonly intent = signal<EmbeddedSignupIntentDto | null>(null);
  private readonly pendingCode = signal<string | null>(null);
  private readonly finish = signal<SignupFinish | null>(null);

  protected readonly showPinForm = computed(
    () => this.phase() === 'validando' && this.pendingCode() !== null && this.finish() !== null,
  );
  protected readonly inProgress = computed(() =>
    ['creando_intencion', 'esperando_meta', 'validando'].includes(this.phase()),
  );
  protected readonly showPrivacyNotice = computed(
    () => !this.showPinForm() && !this.confirmingReplace(),
  );
  protected readonly showTemplateForm = computed(
    () =>
      (this.phase() === 'conectado' || this.phase() === 'conectado_sin_plantillas') &&
      !this.showPinForm() &&
      !this.confirmingReplace(),
  );

  protected readonly digitsOnly = (value: string): string => value.replace(/\D/g, '');

  ngOnInit(): void {
    window.addEventListener('message', this.onWindowMessage);
    const initial = this.initialStatus();
    if (initial) {
      this.apply(initial);
    } else {
      void this.refreshStatus();
    }
  }

  ngOnDestroy(): void {
    window.removeEventListener('message', this.onWindowMessage);
  }

  protected start(): void {
    if (this.busy() || this.confirmingReplace() || this.showPinForm()) return;
    if (this.status()?.connected) {
      this.confirmingReplace.set(true);
      return;
    }
    void this.beginSignup();
  }

  protected confirmReplace(): void {
    void this.beginSignup();
  }

  protected dismissReplace(): void {
    this.confirmingReplace.set(false);
  }

  protected onPin(value: string): void {
    this.pin.set(value);
    this.pinError.set(undefined);
  }

  protected submitPin(): void {
    if (this.busy()) return;
    const error = validatePin(this.pin());
    this.pinError.set(error ?? undefined);
    if (error) return;

    const intent = this.intent();
    const code = this.pendingCode();
    const finish = this.finish();
    if (!intent || !code || !finish) return;

    const payload: EmbeddedSignupCompletionPayload = {
      intentId: intent.intentId,
      state: intent.state,
      code,
      wabaId: finish.wabaId,
      phoneNumberId: finish.phoneNumberId,
      businessId: finish.businessId,
      pin: this.pin(),
    };

    this.busy.set(true);
    void this.complete(payload);
  }

  protected focusTemplates(): void {
    this.host.nativeElement
      .querySelector<HTMLInputElement>('#whatsapp-template-recordatorio')
      ?.focus();
  }

  protected async saveTemplates(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.templateError.set(null);
    this.templateSaved.set(false);

    const payload: WhatsAppTemplatesPayload = {
      reminderTemplate: blankToNull(this.reminderTemplate()),
      confirmationTemplate: blankToNull(this.confirmationTemplate()),
      verificationTemplate: blankToNull(this.verificationTemplate()),
      templateLanguage: this.templateLanguage().trim() || 'es',
    };

    try {
      const status =
        this.mode() === 'platform'
          ? await this.api.savePlatformWhatsAppTemplates(this.clinicId() ?? 0, payload)
          : await this.api.saveClinicWhatsAppTemplates(payload);
      this.apply(status);
      this.templateSaved.set(true);
      this.statusChange.emit(status);
    } catch (caught) {
      this.templateError.set(
        caught instanceof ApiError && caught.message ? caught.message : CONNECT_COPY.templatesError,
      );
    } finally {
      this.busy.set(false);
    }
  }

  private async complete(payload: EmbeddedSignupCompletionPayload): Promise<void> {
    try {
      const status =
        this.mode() === 'platform'
          ? await this.api.completePlatformWhatsAppSignup(this.clinicId() ?? 0, payload)
          : await this.api.completeWhatsAppSignup(payload);
      this.apply(status);
      this.statusChange.emit(status);
      this.resetSignup();
    } catch (caught) {
      this.fail(caught);
    } finally {
      this.busy.set(false);
    }
  }

  private async beginSignup(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.confirmingReplace.set(false);
    this.errorMessage.set(null);
    this.phase.set('creando_intencion');

    try {
      const intent =
        this.mode() === 'platform'
          ? await this.api.createPlatformWhatsAppSignupIntent(this.clinicId() ?? 0)
          : await this.api.createWhatsAppSignupIntent();
      this.intent.set(intent);

      const sdk = await this.loader.load();
      this.openFacebookLogin(sdk, intent);
    } catch (caught) {
      this.fail(caught);
    } finally {
      this.busy.set(false);
    }
  }

  private openFacebookLogin(sdk: FacebookSdk, intent: EmbeddedSignupIntentDto): void {
    sdk.init({
      appId: intent.appId,
      version: intent.graphVersion,
      xfbml: false,
      cookie: false,
    });
    this.phase.set('esperando_meta');
    sdk.login(
      {
        config_id: intent.configId,
        response_type: 'code',
        override_default_response_type: true,
        extras: { version: 'v4', setup: {} },
      },
      (response) => {
        const code = response.authResponse?.code;
        if (!code) {
          this.cancel();
          return;
        }
        this.pendingCode.set(code);
        this.maybeAskPin();
      },
    );
  }

  private readonly onWindowMessage = (event: MessageEvent): void => {
    if (!isFacebookOrigin(event.origin)) return;
    if (!this.intent()) return;

    const data = event.data as EmbeddedSignupMessage | null;
    if (!data || data.type !== 'WA_EMBEDDED_SIGNUP') return;

    if (data.event === 'CANCEL') {
      this.cancel();
      return;
    }
    if (data.event === 'ERROR') {
      this.failWith(CONNECT_COPY.error);
      return;
    }
    if (data.event === 'FINISH') {
      this.finish.set({
        wabaId: data.waba_id ?? '',
        phoneNumberId: data.phone_number_id ?? '',
        businessId: data.business_id ?? null,
      });
      this.maybeAskPin();
    }
  };

  private maybeAskPin(): void {
    if (this.pendingCode() && this.finish()) {
      this.pinError.set(undefined);
      this.phase.set('validando');
    }
  }

  private cancel(): void {
    this.phase.set('cancelado');
    this.errorMessage.set(null);
    this.resetSignup();
  }

  private resetSignup(): void {
    this.intent.set(null);
    this.pendingCode.set(null);
    this.finish.set(null);
    this.pin.set('');
    this.pinError.set(undefined);
    this.confirmingReplace.set(false);
  }

  private fail(caught: unknown): void {
    const message =
      caught instanceof ApiError && caught.message
        ? caught.message
        : 'No pudimos completar la conexión con WhatsApp. Intenta de nuevo.';
    this.failWith(message);
  }

  private failWith(message: string): void {
    this.errorMessage.set(message);
    this.phase.set('error');
    this.busy.set(false);
  }

  private apply(status: WhatsAppStatusDto): void {
    this.status.set(status);
    this.phase.set(statusPhase(status));
    this.errorMessage.set(null);
    this.reminderTemplate.set(status.reminderTemplate ?? '');
    this.confirmationTemplate.set(status.confirmationTemplate ?? '');
    this.verificationTemplate.set(status.verificationTemplate ?? '');
    this.templateLanguage.set(status.templateLanguage ?? 'es');
    this.templateError.set(null);
    this.templateSaved.set(false);
  }

  private async refreshStatus(): Promise<void> {
    try {
      const status =
        this.mode() === 'platform'
          ? await this.api.platformWhatsAppStatus(this.clinicId() ?? 0)
          : await this.api.clinicWhatsAppStatus();
      this.apply(status);
    } catch {
      // The panel stays in `sin_conexion`; the manual form is still usable.
    }
  }
}
