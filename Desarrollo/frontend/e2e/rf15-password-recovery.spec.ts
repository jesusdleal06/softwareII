import { randomUUID } from 'node:crypto';
import { test, expect } from './support/fixtures';
import { CLINIC_A_ORIGIN, CLINIC_A_SLUG } from './support/hosts';
import { linkFromMailbox } from './support/mailpit';

test('CP-RF15-12: staff recover access with the link delivered by email', async ({ page, api, request }) => {
  const email = `recovery-${randomUUID()}@example.test`;
  const scope = { 'X-Clinic-Slug': CLINIC_A_SLUG };
  const admin = await api.post('/api/v1/auth/login', {
    headers: scope,
    data: { email: 'ana@villadent.co', password: 'villadent2024' },
  });
  expect(admin.ok()).toBe(true);
  const { token } = await admin.json() as { token: string };
  const account = await api.post('/api/v1/staff', {
    headers: { ...scope, Authorization: `Bearer ${token}` },
    data: { name: 'Auxiliar Prueba', email, role: 'AUXILIAR', password: 'original-test-password' },
  });
  expect(account.status()).toBe(201);
  const confirmation = await linkFromMailbox(request, email, 'Verifica tu correo', '/verificar-correo');
  const verified = await api.post('/api/v1/auth/verify-email', {
    headers: scope,
    data: { token: confirmation.searchParams.get('token') },
  });
  expect(verified.status()).toBe(200);

  await page.goto(`${CLINIC_A_ORIGIN}/ingreso`);
  await page.getByRole('link', { name: '¿Olvidaste tu contraseña?' }).click();
  // The login form has a field with the same label: fill only once the recovery page
  // is on screen, or the text lands on the login field that is about to be replaced.
  await expect(page.getByRole('heading', { name: 'Recuperar contraseña' })).toBeVisible();
  await page.getByLabel('Correo electrónico').fill(email);
  await expect(page.getByLabel('Correo electrónico')).toHaveValue(email);
  await page.getByRole('button', { name: 'Enviar enlace' }).click();
  await expect(page.getByRole('status')).toContainText(
    'Si el correo está registrado, te enviamos un enlace para restablecer la contraseña.',
  );

  const link = await linkFromMailbox(
    request, email, 'Restablece tu contraseña', '/restablecer-contrasena', CLINIC_A_ORIGIN,
  );
  const password = 'recovered-test-password';
  await page.goto(link.href);
  await page.getByLabel('Contraseña nueva', { exact: true }).fill(password);
  await page.getByLabel('Confirmar contraseña').fill(password);
  await page.getByRole('button', { name: 'Guardar contraseña' }).click();
  await expect(page.getByRole('status')).toContainText('Actualizamos tu contraseña.');
  await page.getByRole('link', { name: 'Volver al ingreso' }).click();
  await page.getByLabel('Correo electrónico').fill(email);
  await page.getByLabel('Contraseña', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Ingresar' }).click();
  await expect(page).toHaveURL(/\/panel\/agenda$/);
});
