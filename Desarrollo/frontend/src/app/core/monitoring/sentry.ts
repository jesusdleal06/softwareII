import * as Sentry from '@sentry/angular';
import { scrubDeep, sentryEnvironment, sentryTracesSampleRate } from './sentry-scrub';

/** Public by design: a browser DSN only lets a page send events to this one project. */
const SENTRY_DSN =
  'https://bd4d7a6f44319dab44e5d8506093d16d@o4512540405923840.ingest.us.sentry.io/4512540420079616';

/**
 * Starts error and performance monitoring before Angular boots, so a failure while the app
 * starts is reported too. No Session Replay: the screens show patients' names and phones.
 */
export function initSentry(hostname: string): void {
  const environment = sentryEnvironment(hostname);
  Sentry.init({
    dsn: SENTRY_DSN,
    environment,
    // Booking bodies and the session carry patients' names, phones and tokens: collect none.
    dataCollection: {
      userInfo: false,
      cookies: false,
      httpHeaders: false,
      httpBodies: [],
      urlQueryParams: false,
    },
    integrations: [Sentry.browserTracingIntegration()],
    tracesSampleRate: sentryTracesSampleRate(environment),
    // The API is reached on the same origin through the Vercel rewrite.
    tracePropagationTargets: [/^\/api\//],
    beforeSend: (event) => scrubDeep(event),
    beforeSendTransaction: (event) => scrubDeep(event),
    beforeBreadcrumb: (breadcrumb) => scrubDeep(breadcrumb),
  });
}
