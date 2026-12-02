import type { WhatsAppStatusDto } from '../../core/api/api.types';

/** Visual phase of the embedded signup panel (spec §6.2). */
export type WhatsAppPanelPhase =
  | 'sin_conexion'
  | 'creando_intencion'
  | 'esperando_meta'
  | 'validando'
  | 'conectado'
  | 'conectado_sin_plantillas'
  | 'error'
  | 'cancelado'
  | 'desconectado'
  | 'restringido';

/**
 * Exact Spanish copy of the flow (spec §2.3 and §5.7). It lives in one place so the
 * panel, the onboarding notice and the tests speak with the same words.
 */
export const CONNECT_COPY = {
  button: 'Conecta el WhatsApp de tu clínica',
  sinConexion:
    'Tu clínica todavía no tiene un WhatsApp conectado. Los recordatorios no se enviarán hasta que lo conectes.',
  conectado: 'WhatsApp conectado',
  conectadoSinPlantillas:
    'Conectamos el WhatsApp de la clínica. Ahora registra las plantillas de mensajes.',
  desconectado: 'La conexión con WhatsApp se perdió. Vuelve a conectar el número de tu clínica.',
  restringido:
    'Meta restringió la cuenta de WhatsApp de la clínica. Revisa su estado en WhatsApp Manager.',
  cancelado: 'Cancelaste la conexión con Meta. Puedes intentarlo de nuevo cuando quieras.',
  noDisponible: 'La conexión automática con WhatsApp no está disponible.',
  preparando: 'Preparando la conexión…',
  esperando: 'Completa la conexión en la ventana de Meta.',
  validando: 'Estamos verificando tu WhatsApp…',
  error: 'No pudimos completar la conexión con WhatsApp. Intenta de nuevo.',
  manualFallback: 'Si el problema continúa, puedes seguir usando el formulario manual.',
  privacidad:
    'Meta abrirá una ventana para que inicies sesión con la cuenta de WhatsApp Business de tu clínica. Nosotros nunca vemos tu contraseña.',
  pinLabel: 'PIN de 6 dígitos',
  pinHint: 'Escríbelo como lo definiste en WhatsApp Manager.',
  pinSubmit: 'Verificar PIN',
  replaceTitle: 'Ya hay un WhatsApp conectado. Si continúas, reemplazarás la conexión actual.',
  replaceConfirm: 'Reemplazar conexión',
  cancel: 'Cancelar',
  templatesTitle: 'Plantillas de mensajes',
  templatesHint:
    'Escribe los nombres exactos de las plantillas que registraste en WhatsApp Manager.',
  templatesLink: 'Registrar plantillas',
  reminderTemplateLabel: 'Plantilla de recordatorio',
  confirmationTemplateLabel: 'Plantilla de confirmación',
  verificationTemplateLabel: 'Plantilla de verificación',
  templateLanguageLabel: 'Idioma de las plantillas',
  templatesSubmit: 'Guardar plantillas',
  templatesSuccess: 'Guardamos los nombres de las plantillas.',
  templatesError: 'No pudimos guardar los nombres de las plantillas.',
} as const;

/**
 * Accepts only the Meta origins that may deliver `WA_EMBEDDED_SIGNUP` messages.
 * The suffix check runs on the parsed hostname, so `facebook.com.evil.example` fails.
 */
export function isFacebookOrigin(origin: string): boolean {
  if (!origin) return false;
  try {
    const url = new URL(origin);
    return (
      url.protocol === 'https:' &&
      (url.hostname === 'facebook.com' || url.hostname.endsWith('.facebook.com'))
    );
  } catch {
    return false;
  }
}

/** The PIN that WhatsApp Manager uses to register the phone number: exactly six digits. */
export function validatePin(pin: string): string | null {
  if (!pin) return 'El PIN es obligatorio.';
  return /^\d{6}$/.test(pin) ? null : 'El PIN debe tener 6 dígitos.';
}

/** Maps the server status to the phase the panel renders. */
export function statusPhase(status: WhatsAppStatusDto | null): WhatsAppPanelPhase {
  if (!status) return 'sin_conexion';
  if (status.state === 'restringido') return 'restringido';
  if (status.state === 'desconectado' || status.state === 'requiere_reconexion') {
    return 'desconectado';
  }
  if (status.state === 'conectado_sin_plantillas') return 'conectado_sin_plantillas';
  if (status.connected && status.state === 'conectado') {
    const complete = Boolean(
      status.reminderTemplate && status.confirmationTemplate && status.verificationTemplate,
    );
    return complete ? 'conectado' : 'conectado_sin_plantillas';
  }
  return 'sin_conexion';
}
