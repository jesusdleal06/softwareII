// The E2E mailbox turns on real email verification. Confirm the existing
// demo fixtures before Playwright starts so their sign-in contract is unchanged.
const api = 'http://api:8080';
const mailpit = 'http://mailpit:8025';
const emails = ['ana@villadent.co', 'laura@villadent.co'];
const fixtures = ['villadent', 'demo'].flatMap(clinic => emails.map(email => ({ clinic, email })));
const seen = new Set();

async function post(path, body, headers = {}) {
  return fetch(api + path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...headers },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(5_000),
  });
}

async function confirmed({ clinic, email }) {
  const response = await post('/api/v1/auth/login', { email, password: 'villadent2024' }, {
    'X-Clinic-Slug': clinic,
  });
  await response.body?.cancel();
  return response.ok;
}

async function confirmDemonstrationMail() {
  const list = await fetch(mailpit + '/api/v1/messages', { signal: AbortSignal.timeout(5_000) });
  if (!list.ok) throw new Error('Unable to read the test mailbox.');
  const { messages } = await list.json();
  for (const message of messages) {
    if (message.Subject !== 'Verifica tu correo' || seen.has(message.ID) ||
        !message.To.some(recipient => emails.includes(recipient.Address))) continue;

    const detail = await fetch(mailpit + '/api/v1/message/' + encodeURIComponent(message.ID), {
      signal: AbortSignal.timeout(5_000),
    });
    if (!detail.ok) throw new Error('Unable to read the demo confirmation message.');
    const { Text } = await detail.json();
    const link = Text.split(/\r?\n/).find(line => /^https?:\/\/\S+\/verificar-correo\?/.test(line));
    const token = link && new URL(link).searchParams.get('token');
    if (!token) throw new Error('The demo confirmation message is missing its token.');
    const response = await post('/api/v1/auth/verify-email', { token });
    await response.body?.cancel();
    // A previously confirmed message can remain in the mailbox after restarting Compose.
    // The actual login below, not the message, is the readiness check.
    if (!response.ok && response.status !== 400) {
      throw new Error('Demo email confirmation failed: HTTP ' + response.status);
    }
    seen.add(message.ID);
  }
}

const deadline = Date.now() + 45_000;
do {
  await confirmDemonstrationMail();
  const ready = await Promise.all(fixtures.map(confirmed));
  if (ready.every(Boolean)) {
    console.log('Both demo staff accounts can sign in at each clinic.');
    process.exit(0);
  }
  await new Promise(resolve => setTimeout(resolve, 1_000));
} while (Date.now() < deadline);
throw new Error('Demo staff accounts are not ready for E2E sign-in.');
