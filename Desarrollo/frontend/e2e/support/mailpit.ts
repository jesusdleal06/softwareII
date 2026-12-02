import { expect, type APIRequestContext } from '@playwright/test';

const MAILPIT_URL = process.env.E2E_MAILPIT_URL ?? 'http://localhost:8025';

export async function linkFromMailbox(
  request: APIRequestContext,
  recipient: string,
  subject: string,
  expectedPath: string,
  expectedOrigin?: string,
): Promise<URL> {
  let id: string | undefined;
  await expect.poll(async () => {
    const response = await request.get(new URL('/api/v1/search', MAILPIT_URL).href, {
      params: { query: `to:${recipient}` },
    });
    expect(response.ok()).toBe(true);
    const { messages } = await response.json() as {
      messages: { ID: string; Subject: string; To: { Address: string }[] }[];
    };
    id = messages.find(message =>
      message.Subject === subject &&
      message.To.some(address => address.Address === recipient),
    )?.ID;
    return Boolean(id);
  }, { message: 'Mailpit receives the expected email', timeout: 20_000 }).toBe(true);

  const response = await request.get(new URL(`/api/v1/message/${id}`, MAILPIT_URL).href);
  expect(response.ok()).toBe(true);
  const { Text } = await response.json() as { Text: string };
  for (const line of Text.split(/\r?\n/)) {
    if (!/^https?:\/\//.test(line)) continue;
    const url = new URL(line);
    if (url.pathname === expectedPath && (!expectedOrigin || url.origin === expectedOrigin)
        && url.searchParams.get('token')) return url;
  }
  throw new Error('Mailpit message has no link with the expected path, origin and token.');
}
