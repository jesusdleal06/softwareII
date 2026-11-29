import { isPlatformHost } from './platform-host';

/**
 * The rule mirrors `TenantResolutionFilter#isPlatformHost` of the API:
 * `app.platform.domain` and `app.platform.admin-domain` (S8). These are the hosts the
 * backend refuses to serve a clinic on, so the client must not look for one there.
 */
describe('isPlatformHost', () => {
  it('recognises the admin host of the local stack', () => {
    expect(isPlatformHost('admin.localhost')).toBe(true);
  });

  it('recognises the platform domain and its admin host', () => {
    expect(isPlatformHost('agendapro.co')).toBe(true);
    expect(isPlatformHost('admin.agendapro.co')).toBe(true);
  });

  it('normalizes the way ReservedHosts does: case, port and blanks', () => {
    expect(isPlatformHost('ADMIN.LocalHost:4200')).toBe(true);
    expect(isPlatformHost('  admin.agendapro.co  ')).toBe(true);
    expect(isPlatformHost('Admin.AgendaPro.Co:443')).toBe(true);
    expect(isPlatformHost('')).toBe(false);
    expect(isPlatformHost('   ')).toBe(false);
  });

  it('does not treat a clinic host as the platform', () => {
    expect(isPlatformHost('villadent.localhost')).toBe(false);
    expect(isPlatformHost('villadent.agendapro.co')).toBe(false);
    expect(isPlatformHost('www.villadent.co')).toBe(false);
  });

  it('does not treat the bare development host as the platform: it serves the default clinic', () => {
    expect(isPlatformHost('localhost')).toBe(false);
    expect(isPlatformHost('localhost:4200')).toBe(false);
    expect(isPlatformHost('127.0.0.1')).toBe(false);
  });

  it('does not treat a custom domain whose first label is «admin» as the platform', () => {
    expect(isPlatformHost('admin.villadent.co')).toBe(false);
    expect(isPlatformHost('admin.odontologia-sonrisas.com')).toBe(false);
  });
});
