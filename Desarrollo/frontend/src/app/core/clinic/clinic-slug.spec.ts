import { clinicSlugFromHostname } from './clinic-slug';

describe('clinicSlugFromHostname', () => {
  it('takes the first label of a clinic subdomain', () => {
    expect(clinicSlugFromHostname('villadent.localhost')).toBe('villadent');
    expect(clinicSlugFromHostname('odontologia-sonrisas.agendapro.co')).toBe(
      'odontologia-sonrisas',
    );
  });

  it('is case insensitive and ignores a trailing dot', () => {
    expect(clinicSlugFromHostname('VillaDent.LocalHost.')).toBe('villadent');
  });

  it('has no slug for a bare host, so the site never asks for a clinic called localhost', () => {
    expect(clinicSlugFromHostname('localhost')).toBeNull();
    expect(clinicSlugFromHostname('')).toBeNull();
  });

  it('has no slug for an IPv4 address', () => {
    expect(clinicSlugFromHostname('127.0.0.1')).toBeNull();
    expect(clinicSlugFromHostname('192.168.1.50')).toBeNull();
  });

  it('skips the www label of a custom domain', () => {
    expect(clinicSlugFromHostname('www.villadent.co')).toBe('villadent');
  });

  it('skips a label that is not a valid slug', () => {
    expect(clinicSlugFromHostname('_dmarc.villadent.co')).toBeNull();
  });
});
