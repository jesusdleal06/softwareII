import { DOCUMENT } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  InjectionToken,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { ApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import {
  ClinicEmailDto,
  ClinicEmailPayload,
  ClinicWhatsAppDto,
  ClinicWhatsAppPayload,
  CreateClinicPayload,
  PlatformClinicDto,
} from '../../../core/api/api.types';
import { clinicSlugFromHostname } from '../../../core/clinic/clinic-slug';
import { AlertMessage } from '../../../shared/ui/alert-message';
import { BigButton } from '../../../shared/ui/big-button';
import { TextField } from '../../../shared/ui/field';
import { ClinicCreateForm } from '../components/clinic-create-form';
import { ClinicEmailForm } from '../components/clinic-email-form';
import { ClinicWhatsAppForm } from '../components/clinic-whatsapp-form';

const LOAD_ERROR = 'No pudimos cargar las clínicas. Intenta de nuevo.';
const DOMAIN_SAVED = 'Guardamos el dominio propio de la clínica.';

/**
 * Where the page is open. A token of its own, defaulting to the real location, so a spec
 * can place the panel on any host and check the address it prints for a new clinic (S8).
 */
export const PAGE_HOST = new InjectionToken<Pick<Location, 'protocol' | 'hostname' | 'port'>>(
  'PAGE_HOST',
  { providedIn: 'root', factory: () => inject(DOCUMENT).location },
);

/**
 * Public address of a clinic site: the platform panel runs on `admin.<domain>` and each
 * clinic on `<slug>.<domain>`, so the slug replaces the platform host's first label while
 * the protocol and port stay. A host without that shape — a bare `localhost`, an IPv4 or
 * IPv6 address — yields `null`: the caller names the slug instead of inventing an address.
 */
function publicSiteUrl(
  host: Pick<Location, 'protocol' | 'hostname' | 'port'>,
  slug: string,
): string | null {
  const hostname = (host.hostname ?? '').replace(/\.$/, '');
  // `clinicSlugFromHostname` already owns what a host with a replaceable label is.
  if (!host.protocol || !clinicSlugFromHostname(hostname)) return null;
  const domain = hostname.split('.').slice(1).join('.');
  return `${host.protocol}//${slug}.${domain}${host.port ? `:${host.port}` : ''}`;
}

/**
 * Platform administration of the clinics (S8): the list, the creation of a clinic with
 * its first auxiliary, activating and deactivating, the custom domain, the WhatsApp
 * credentials and the SMTP mailbox identity mail leaves through (S4).
 *
 * The page never keeps a WhatsApp token nor an application password: each form is the
 * only place its secret is typed, it is sent once and the answer of the backend has no
 * secret field, so the summaries below can only show the visible configuration.
 */
@Component({
  selector: 'app-platform-clinics-page',
  imports: [ClinicCreateForm, ClinicWhatsAppForm, ClinicEmailForm, TextField, BigButton, AlertMessage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  // Horizontal padding of its own: the platform screens live outside the staff shell, so
  // nothing else separates them from the edge of the window (S8).
  host: { class: 'flex flex-col gap-6 px-4 py-6 sm:px-6 lg:px-8' },
  template: `
    <div class="page-header flex flex-col gap-2">
      <h1 class="page-title">Clínicas de la plataforma</h1>
      <p class="page-subtitle text-pretty">
        Cada clínica tiene su propio sitio, su horario y su cuenta de WhatsApp.
      </p>
    </div>

    @if (loading()) {
      <p role="status" aria-live="polite" class="text-sm text-muted-foreground">
        Cargando las clínicas…
      </p>
    } @else if (loadError(); as message) {
      <div class="card flex flex-col gap-4">
        <p appAlertMessage>{{ message }}</p>
        <div>
          <button type="button" appBigButton size="md" (click)="load()">Reintentar</button>
        </div>
      </div>
    } @else {
      @if (notice(); as message) {
        <p role="status" class="rounded-md border border-border bg-secondary px-4 py-3 text-sm text-foreground">
          {{ message }}
        </p>
      }

      <div class="flex flex-wrap items-center gap-3">
        <button type="button" appBigButton size="md" id="nueva-clinica" (click)="toggleCreate()">
          Nueva clínica
        </button>
      </div>

      @if (creating()) {
        <app-clinic-create-form
          [saving]="saving()"
          [submitError]="createError()"
          (submitForm)="create($event)"
          (cancelForm)="cancelCreate()"
        />
      }

      <ul class="flex flex-col gap-4">
        @for (clinic of clinics(); track clinic.id) {
          <li class="card flex flex-col gap-4" [attr.data-clinica]="clinic.slug">
            <div class="flex flex-wrap items-start justify-between gap-3">
              <div class="flex flex-col gap-1">
                <p class="text-base font-semibold text-foreground">{{ clinic.name }}</p>
                <p class="text-sm text-muted-foreground">
                  {{ clinic.slug }} · {{ clinic.active ? 'Activa' : 'Inactiva' }} ·
                  {{ clinic.customDomain ?? 'Sin dominio propio' }}
                </p>
              </div>
              <div class="flex flex-wrap gap-2">
                <button
                  type="button"
                  appBigButton
                  size="md"
                  [id]="'activacion-' + clinic.id"
                  (click)="setActive(clinic)"
                >
                  {{ clinic.active ? 'Desactivar' : 'Activar' }}
                </button>
                <button
                  type="button"
                  appBigButton
                  size="md"
                  variant="secondary"
                  [id]="'dominio-accion-' + clinic.id"
                  (click)="openDomain(clinic)"
                >
                  Dominio propio
                </button>
                <button
                  type="button"
                  appBigButton
                  size="md"
                  variant="secondary"
                  [id]="'whatsapp-accion-' + clinic.id"
                  (click)="openWhatsApp(clinic)"
                >
                  Credenciales de WhatsApp
                </button>
                <button
                  type="button"
                  appBigButton
                  size="md"
                  variant="secondary"
                  [id]="'correo-accion-' + clinic.id"
                  (click)="openEmail(clinic)"
                >
                  Credenciales de correo
                </button>
                <button
                  type="button"
                  appBigButton
                  size="md"
                  variant="secondary"
                  [id]="'invitacion-accion-' + clinic.id"
                  (click)="resendInvitation(clinic)"
                >
                  Reenviar invitación
                </button>
              </div>
            </div>

            @if (actionError(); as message) {
              <p appAlertMessage>{{ message }}</p>
            }

            @if (domainFor() === clinic.id) {
              <div class="flex flex-col gap-3 sm:flex-row sm:items-end">
                <app-text-field
                  [fieldId]="'dominio-' + clinic.id"
                  label="Dominio propio"
                  placeholder="www.miclinica.com"
                  hint="Solo el nombre del dominio, sin https ni rutas."
                  autocomplete="off"
                  inputClass="sm:w-80"
                  [value]="domainDraft()"
                  (valueChange)="domainDraft.set($event)"
                />
                <div class="flex flex-wrap gap-2">
                  <button type="button" appBigButton size="md" (click)="saveDomain(clinic)">
                    Guardar dominio
                  </button>
                  <button
                    type="button"
                    appBigButton
                    size="md"
                    variant="ghost"
                    (click)="closeDomain()"
                  >
                    Cancelar
                  </button>
                </div>
              </div>
            }

            @if (whatsAppFor() === clinic.id) {
              <app-clinic-whatsapp-form
                [clinicName]="clinic.name"
                [saving]="saving()"
                [submitError]="whatsAppError()"
                (submitForm)="saveWhatsApp(clinic, $event)"
              />
            } @else if (credentialsOf(clinic.id); as saved) {
              <p class="text-sm text-muted-foreground text-pretty">{{ credentialsLine(saved) }}</p>
            }

            @if (emailFor() === clinic.id) {
              <app-clinic-email-form
                [clinicName]="clinic.name"
                [saving]="saving()"
                [submitError]="emailError()"
                (submitForm)="saveEmail(clinic, $event)"
              />
            } @else if (emailOf(clinic.id); as savedEmail) {
              <p class="text-sm text-muted-foreground text-pretty">{{ emailLine(savedEmail) }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class PlatformClinicsPage implements OnInit {
  private readonly api = inject(ClinicApi);
  private readonly host = inject(PAGE_HOST);

  protected readonly clinics = signal<PlatformClinicDto[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  /** Set while the create form is open. */
  protected readonly creating = signal(false);
  protected readonly saving = signal(false);
  protected readonly createError = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  /** Clinic whose custom-domain input is open, and what is typed in it. */
  protected readonly domainFor = signal<number | null>(null);
  protected readonly domainDraft = signal('');
  /** Clinic whose WhatsApp form is open, with the error of its last save, if any. */
  protected readonly whatsAppFor = signal<number | null>(null);
  protected readonly whatsAppError = signal<string | null>(null);
  /** Credentials as the backend answered them: the token is not part of them. */
  private readonly credentials = signal<ReadonlyMap<number, ClinicWhatsAppDto>>(new Map());
  /** Clinic whose SMTP form is open, with the error of its last save, if any (S4). */
  protected readonly emailFor = signal<number | null>(null);
  protected readonly emailError = signal<string | null>(null);
  /** Mailbox as the backend answered it: the application password is not part of it. */
  private readonly mailboxes = signal<ReadonlyMap<number, ClinicEmailDto>>(new Map());

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  protected async load(): Promise<void> {
    this.loading.set(true);
    this.loadError.set(null);
    try {
      this.clinics.set(await this.api.platformClinics());
    } catch {
      this.loadError.set(LOAD_ERROR);
    } finally {
      this.loading.set(false);
    }
  }

  protected toggleCreate(): void {
    this.createError.set(null);
    this.notice.set(null);
    this.creating.update((open) => !open);
  }

  /**
   * «Cancelar» of the create form: closes it without calling the API. The form is
   * destroyed, so whatever was typed is dropped and reopening «Nueva clínica» starts
   * empty instead of resuming the abandoned draft.
   */
  protected cancelCreate(): void {
    if (this.saving()) return;
    this.createError.set(null);
    this.creating.set(false);
  }

  protected async create(payload: CreateClinicPayload): Promise<void> {
    if (this.saving()) return;
    this.saving.set(true);
    this.createError.set(null);
    this.notice.set(null);
    try {
      const created = await this.api.createClinic(payload);
      this.clinics.update((clinics) => [...clinics, created]);
      this.creating.set(false);
      this.notice.set(this.createdMessage(created));
    } catch (caught) {
      this.createError.set(this.messageOf(caught));
    } finally {
      this.saving.set(false);
    }
  }

  protected async setActive(clinic: PlatformClinicDto): Promise<void> {
    await this.change(clinic, () => this.api.setClinicActive(clinic.id, !clinic.active));
  }

  /**
   * Reissues the confirmation link of the clinic's pending first auxiliary (S5). It is the
   * only way back for a clinic whose invitation failed to leave or expired: the staff resend
   * needs a signed-in auxiliary, and a new clinic only has the pending one.
   */
  protected async resendInvitation(clinic: PlatformClinicDto): Promise<void> {
    if (this.saving()) return;
    this.saving.set(true);
    this.actionError.set(null);
    this.notice.set(null);
    try {
      await this.api.resendAssistantVerification(clinic.id);
      this.notice.set(`Reenviamos la invitación al auxiliar de ${clinic.name}.`);
    } catch (caught) {
      this.actionError.set(this.messageOf(caught));
    } finally {
      this.saving.set(false);
    }
  }

  protected openDomain(clinic: PlatformClinicDto): void {
    this.actionError.set(null);
    this.notice.set(null);
    this.domainFor.set(clinic.id);
    this.domainDraft.set(clinic.customDomain ?? '');
  }

  protected closeDomain(): void {
    this.domainFor.set(null);
    this.domainDraft.set('');
  }

  protected async saveDomain(clinic: PlatformClinicDto): Promise<void> {
    if (this.saving()) return;
    const domain = this.domainDraft().trim();
    const changed = await this.change(clinic, () => this.api.setClinicDomain(clinic.id, domain));
    if (changed) {
      this.closeDomain();
      this.notice.set(DOMAIN_SAVED);
    }
  }

  protected openWhatsApp(clinic: PlatformClinicDto): void {
    this.actionError.set(null);
    this.notice.set(null);
    this.whatsAppError.set(null);
    this.whatsAppFor.set(clinic.id);
  }

  protected async saveWhatsApp(
    clinic: PlatformClinicDto,
    payload: ClinicWhatsAppPayload,
  ): Promise<void> {
    if (this.saving()) return;
    this.saving.set(true);
    this.whatsAppError.set(null);
    this.notice.set(null);
    try {
      const saved = await this.api.saveClinicWhatsApp(clinic.id, payload);
      this.credentials.update((credentials) => new Map(credentials).set(clinic.id, saved));
      // The form is unmounted with the credentials it held, including the typed token.
      this.whatsAppFor.set(null);
      this.notice.set(
        `Guardamos las credenciales de WhatsApp de ${clinic.name}. El token no se vuelve a mostrar.`,
      );
    } catch (caught) {
      this.whatsAppError.set(this.messageOf(caught));
    } finally {
      this.saving.set(false);
    }
  }

  protected credentialsOf(id: number): ClinicWhatsAppDto | null {
    return this.credentials().get(id) ?? null;
  }

  /** What the platform may read back: never the token, only how the account is set up. */
  protected credentialsLine(saved: ClinicWhatsAppDto): string {
    const confirmation = saved.confirmationTemplate
      ? `confirmación ${saved.confirmationTemplate}`
      : 'confirmación sin configurar';
    return (
      `WhatsApp: ${saved.businessNumber} · número ${saved.phoneNumberId} · ` +
      `plantilla de recordatorio ${saved.reminderTemplate} · ${confirmation} ` +
      `(${saved.templateLanguage}). El token no se vuelve a mostrar.`
    );
  }

  protected openEmail(clinic: PlatformClinicDto): void {
    this.actionError.set(null);
    this.notice.set(null);
    this.emailError.set(null);
    this.emailFor.set(clinic.id);
  }

  protected async saveEmail(
    clinic: PlatformClinicDto,
    payload: ClinicEmailPayload,
  ): Promise<void> {
    if (this.saving()) return;
    this.saving.set(true);
    this.emailError.set(null);
    this.notice.set(null);
    try {
      const saved = await this.api.saveClinicEmail(clinic.id, payload);
      this.mailboxes.update((mailboxes) => new Map(mailboxes).set(clinic.id, saved));
      // The form is unmounted with the credentials it held, including the typed secret.
      this.emailFor.set(null);
      this.notice.set(
        `Guardamos las credenciales de correo de ${clinic.name}. El secreto no se vuelve a mostrar.`,
      );
    } catch (caught) {
      this.emailError.set(this.messageOf(caught));
    } finally {
      this.saving.set(false);
    }
  }

  protected emailOf(id: number): ClinicEmailDto | null {
    return this.mailboxes().get(id) ?? null;
  }

  /** What the platform may read back: never the secret, only the mailbox it configured. */
  protected emailLine(saved: ClinicEmailDto): string {
    const sender = saved.senderName
      ? `${saved.senderName} <${saved.sender}>`
      : saved.sender;
    return (
      `Correo: ${sender} · ${saved.host}:${saved.port}. ` +
      'El secreto no se vuelve a mostrar.'
    );
  }

  /** The owner learns the clinic exists and where its site lives, at every host. */
  private createdMessage(clinic: PlatformClinicDto): string {
    const created = `Creamos la clínica ${clinic.name}.`;
    const site = publicSiteUrl(this.host, clinic.slug);
    const address = site
      ? `${created} Su sitio público es ${site}.`
      : `${created} Su sitio público se publica con el identificador ${clinic.slug}.`;
    return clinic.invitationDelivered
      ? address
      : `${address} La invitación del auxiliar no salió: reenvíala con «Reenviar invitación».`;
  }

  /** Applies one change of a clinic and keeps the row in step with the answer. */
  private async change(
    clinic: PlatformClinicDto,
    call: () => Promise<PlatformClinicDto>,
  ): Promise<boolean> {
    if (this.saving()) return false;
    this.saving.set(true);
    this.actionError.set(null);
    this.notice.set(null);
    try {
      const updated = await call();
      this.clinics.update((clinics) => clinics.map((entry) => (entry.id === updated.id ? updated : entry)));
      return true;
    } catch (caught) {
      this.actionError.set(this.messageOf(caught));
      return false;
    } finally {
      this.saving.set(false);
    }
  }

  /** The backend words every rejection; a failure without one gets a plain sentence. */
  private messageOf(caught: unknown): string {
    return caught instanceof ApiError && caught.message
      ? caught.message
      : 'No pudimos guardar el cambio. Intenta de nuevo.';
  }
}
