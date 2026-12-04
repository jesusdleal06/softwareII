import { scrubDeep, scrubUrl, sentryEnvironment, sentryTracesSampleRate } from './sentry-scrub';

describe('scrubUrl', () => {
  it('hides the personal appointment link token of the public site', () => {
    expect(scrubUrl('https://villadent.agendapro-app.me/cita/AbC123-xyz_9')).toBe(
      'https://villadent.agendapro-app.me/cita/[token]',
    );
  });

  it('hides the token of the managed appointment API, keeping the action', () => {
    expect(scrubUrl('/api/v1/public/appointments/manage/AbC123/reschedule')).toBe(
      '/api/v1/public/appointments/manage/[token]/reschedule',
    );
  });

  it('hides token query parameters and keeps the others', () => {
    expect(scrubUrl('/restablecer-contrasena?token=s3cr3t&x=1')).toBe('/restablecer-contrasena?token=[Filtered]&x=1');
    expect(scrubUrl('/webhook?hub.mode=subscribe&hub.verify_token=abc')).toBe(
      '/webhook?hub.mode=subscribe&hub.verify_token=[Filtered]',
    );
  });

  it('leaves a URL without secrets untouched', () => {
    expect(scrubUrl('/api/v1/public/dentists')).toBe('/api/v1/public/dentists');
  });
});

describe('scrubDeep', () => {
  it('scrubs every string of an event, nested in objects and arrays', () => {
    const event = {
      request: { url: 'https://x.me/cita/tok1' },
      breadcrumbs: [{ data: { url: '/api/v1/public/appointments/manage/tok2', status_code: 200 } }],
    };
    expect(scrubDeep(event)).toEqual({
      request: { url: 'https://x.me/cita/[token]' },
      breadcrumbs: [{ data: { url: '/api/v1/public/appointments/manage/[token]', status_code: 200 } }],
    });
  });
});

describe('sentryEnvironment', () => {
  it('reports local hosts as development and every other host as production', () => {
    expect(sentryEnvironment('localhost')).toBe('development');
    expect(sentryEnvironment('villadent.localhost')).toBe('development');
    expect(sentryEnvironment('127.0.0.1')).toBe('development');
    expect(sentryEnvironment('villadent.agendapro-app.me')).toBe('production');
    expect(sentryEnvironment('citas.villadent.com')).toBe('production');
  });

  it('samples every trace locally and one in ten in production', () => {
    expect(sentryTracesSampleRate('development')).toBe(1);
    expect(sentryTracesSampleRate('production')).toBe(0.1);
  });
});
