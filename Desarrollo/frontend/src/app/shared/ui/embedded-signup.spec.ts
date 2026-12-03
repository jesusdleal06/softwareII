import { describe, expect, it } from 'vitest';
import type { WhatsAppStatusDto } from '../../core/api/api.types';
import { CONNECT_COPY, isFacebookOrigin, statusPhase, validatePin } from './embedded-signup';

const BASE: WhatsAppStatusDto = {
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

describe('embedded signup helpers', () => {
  it('S5 §4: accepts message origins from facebook.com and its subdomains', () => {
    expect(isFacebookOrigin('https://facebook.com')).toBe(true);
    expect(isFacebookOrigin('https://www.facebook.com')).toBe(true);
    expect(isFacebookOrigin('https://web.facebook.com')).toBe(true);
  });

  it('S5 §4: rejects message origins outside facebook.com', () => {
    expect(isFacebookOrigin('https://evil.example')).toBe(false);
    expect(isFacebookOrigin('https://notfacebook.com')).toBe(false);
    expect(isFacebookOrigin('https://facebook.com.evil.example')).toBe(false);
    expect(isFacebookOrigin('http://www.facebook.com')).toBe(false);
    expect(isFacebookOrigin('')).toBe(false);
  });

  it('S5 §5.7: accepts only six-digit PINs', () => {
    expect(validatePin('123456')).toBeNull();
    expect(validatePin('12345')).toBe('El PIN debe tener 6 dígitos.');
    expect(validatePin('1234567')).toBe('El PIN debe tener 6 dígitos.');
    expect(validatePin('12a456')).toBe('El PIN debe tener 6 dígitos.');
    expect(validatePin('')).toBe('El PIN es obligatorio.');
  });

  it('S5 §6.2: derives the phase from the server status', () => {
    expect(statusPhase(null)).toBe('sin_conexion');
    expect(statusPhase({ ...BASE, connected: true, state: 'conectado' })).toBe(
      'conectado_sin_plantillas',
    );
    expect(
      statusPhase({
        ...BASE,
        connected: true,
        state: 'conectado',
        reminderTemplate: 'recordatorio',
        confirmationTemplate: 'confirmacion',
        verificationTemplate: 'verificacion',
      }),
    ).toBe('conectado');
    expect(statusPhase({ ...BASE, state: 'desconectado' })).toBe('desconectado');
    expect(statusPhase({ ...BASE, state: 'requiere_reconexion' })).toBe('desconectado');
    expect(statusPhase({ ...BASE, state: 'restringido' })).toBe('restringido');
  });
});

describe('embedded signup copy', () => {
  it('S5 §2.3: keeps the exact Spanish copy of the flow', () => {
    expect(CONNECT_COPY.button).toBe('Conecta el WhatsApp de tu clínica');
    expect(CONNECT_COPY.cancelado).toBe(
      'Cancelaste la conexión con Meta. Puedes intentarlo de nuevo cuando quieras.',
    );
    expect(CONNECT_COPY.sinConexion).toBe(
      'Tu clínica todavía no tiene un WhatsApp conectado. Los recordatorios no se enviarán hasta que lo conectes.',
    );
    expect(CONNECT_COPY.conectadoSinPlantillas).toBe(
      'Conectamos el WhatsApp de la clínica. Ahora registra las plantillas de mensajes.',
    );
    expect(CONNECT_COPY.desconectado).toBe(
      'La conexión con WhatsApp se perdió. Vuelve a conectar el número de tu clínica.',
    );
    expect(CONNECT_COPY.noDisponible).toBe(
      'La conexión automática con WhatsApp no está disponible.',
    );
  });
});
