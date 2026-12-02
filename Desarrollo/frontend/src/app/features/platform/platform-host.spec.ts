import { clinicSiteUrl } from './platform-host';

describe('clinicSiteUrl', () => {
  it('uses the verified custom domain of the clinic', () => {
    expect(
      clinicSiteUrl(
        { protocol: 'https:', hostname: 'admin.agendapro.co', port: '' },
        { slug: 'villadent', customDomain: 'clinica-demo.com' },
      ),
    ).toBe('https://clinica-demo.com');
  });

  it('normalizes the stored custom domain', () => {
    expect(
      clinicSiteUrl(
        { protocol: 'http:', hostname: 'admin.localhost', port: '4200' },
        { slug: 'villadent', customDomain: ' Clinica-Demo.com. ' },
      ),
    ).toBe('https://clinica-demo.com');
  });

  it('builds the clinic site from the domain of the platform host', () => {
    expect(
      clinicSiteUrl(
        { protocol: 'https:', hostname: 'admin.agendapro.co', port: '' },
        { slug: 'villadent', customDomain: null },
      ),
    ).toBe('https://villadent.agendapro.co');
  });

  it('keeps the port of a local platform host', () => {
    expect(
      clinicSiteUrl(
        { protocol: 'http:', hostname: 'admin.localhost', port: '4200' },
        { slug: 'villadent', customDomain: null },
      ),
    ).toBe('http://villadent.localhost:4200');
  });

  it('does not invent an address for a host without a domain', () => {
    for (const hostname of ['localhost', '192.168.1.10', '127.0.0.1']) {
      expect(
        clinicSiteUrl(
          { protocol: 'http:', hostname, port: '4200' },
          { slug: 'villadent', customDomain: null },
        ),
      ).toBeNull();
    }
  });

  it('does not invent an address without a protocol or a host', () => {
    expect(
      clinicSiteUrl(
        { protocol: '', hostname: 'admin.localhost', port: '4200' },
        { slug: 'villadent', customDomain: null },
      ),
    ).toBeNull();
    expect(
      clinicSiteUrl(
        { protocol: 'http:', hostname: '', port: '4200' },
        { slug: 'villadent', customDomain: null },
      ),
    ).toBeNull();
  });
});
