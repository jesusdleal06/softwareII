import { test as base, expect, request, type APIRequestContext } from '@playwright/test';
import { API_URL } from './hosts';

// Same API the suite always used, now shared with the clinic-host helpers. Every spec
// but the two-clinic one talks to it without a clinic header, so it gets the default clinic.
export { API_URL };

export const test = base.extend<{ api: APIRequestContext }>({
  api: async ({}, use) => {
    const context = await request.newContext({ baseURL: API_URL });
    await use(context);
    await context.dispose();
  },
});

export { expect };
