import { setPlatformHosts } from './platform-host';
import { clinicRequestTarget, clinicSlugFromHostname } from './clinic-slug';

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

describe('clinicRequestTarget', () => {
  it('CP-RF14-21: uses an exact custom hostname rather than its first label', () => {
    expect(clinicRequestTarget('Villadent.Otro.com.')).toEqual({ host: 'villadent.otro.com' });
  });

  it('uses slugs on the published platform domain and localhost, but not on admin', () => {
    setPlatformHosts({ domain: 'agenda.example', adminDomain: 'ops.example' });
    try {
      expect(clinicRequestTarget('villadent.agenda.example')).toEqual({ slug: 'villadent' });
      expect(clinicRequestTarget('villadent.localhost')).toEqual({ slug: 'villadent' });
      expect(clinicRequestTarget('ops.example')).toBeNull();
      expect(clinicRequestTarget('agenda.example.')).toBeNull();
      // CP-RF14-38: www of the platform domain is the product site, never a clinic.
      expect(clinicRequestTarget('www.agenda.example')).toBeNull();
    } finally {
      setPlatformHosts(null);
    }
  });
});
