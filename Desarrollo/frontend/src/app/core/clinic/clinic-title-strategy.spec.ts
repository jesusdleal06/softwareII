import { Component, signal, WritableSignal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, Routes, TitleStrategy } from '@angular/router';
import { ClinicConfig, ClinicConfigService } from './clinic-config.service';
import { ClinicTitleStrategy } from './clinic-title-strategy';
import { NEUTRAL_TITLE } from './clinic-branding';
import { VILLADENT } from '../../shared/testing/clinic-config.fixture';

/** Routes with the titles the app ships, rendered by a blank screen. */
@Component({ selector: 'app-title-probe', template: '' })
class TitleProbe {}

const ROUTES: Routes = [
  { path: '', component: TitleProbe, title: 'AgendaPro' },
  { path: 'agendar', component: TitleProbe, title: 'Agendar cita · AgendaPro' },
  { path: 'panel', component: TitleProbe, title: 'Panel del personal · AgendaPro' },
];

describe('ClinicTitleStrategy', () => {
  let clinic: WritableSignal<ClinicConfig | null>;
  let router: Router;

  function setup(initial: ClinicConfig | null = VILLADENT): void {
    clinic = signal(initial);
    TestBed.configureTestingModule({
      providers: [
        provideRouter(ROUTES),
        // Later provider wins, exactly as `app.config.ts` registers it after `provideRouter`.
        { provide: TitleStrategy, useClass: ClinicTitleStrategy },
        { provide: ClinicConfigService, useValue: { clinic: clinic.asReadonly() } },
      ],
    });
    router = TestBed.inject(Router);
  }

  async function navigate(url: string): Promise<void> {
    await router.navigateByUrl(url);
    // A clinic that arrives late reaches the title through an effect: let it run.
    TestBed.tick();
  }

  it('names the tab after the clinic of the host on the landing route', async () => {
    setup();
    await navigate('/');
    expect(document.title).toBe('Centro Odontológico Villadent · AgendaPro');
  });

  it('keeps the route label in front of the clinic name', async () => {
    setup();
    await navigate('/panel');
    expect(document.title).toBe(
      'Panel del personal · Centro Odontológico Villadent · AgendaPro',
    );
  });

  it('keeps the clinic name when the visitor moves to another route', async () => {
    setup();
    await navigate('/');
    await navigate('/agendar');

    // The defect: the default strategy put the static route title back on every
    // navigation, so the tab of every host read «Agendar cita · AgendaPro».
    expect(document.title).toBe(
      'Agendar cita · Centro Odontológico Villadent · AgendaPro',
    );
    expect(document.title).not.toBe('Agendar cita · AgendaPro');
  });

  it('keeps the neutral product name on a host with no clinic', async () => {
    setup(null);
    await navigate('/');
    expect(document.title).toBe(NEUTRAL_TITLE);

    await navigate('/agendar');
    expect(document.title).toBe('Agendar cita · AgendaPro');
    expect(document.title).not.toMatch(/villadent/i);
  });

  it('re-names the current route when the clinic arrives after the first navigation', async () => {
    setup(null);
    await navigate('/panel');
    expect(document.title).toBe('Panel del personal · AgendaPro');

    clinic.set(VILLADENT);
    TestBed.tick();

    expect(document.title).toBe(
      'Panel del personal · Centro Odontológico Villadent · AgendaPro',
    );
  });
});
