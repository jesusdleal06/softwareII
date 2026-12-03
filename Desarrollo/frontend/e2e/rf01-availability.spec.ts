import { expect, test } from './support/fixtures';
import {
  DEMO_AUXILIAR,
  bookPublic,
  findSlot,
  getAvailability,
  loginApi,
  registerDentist,
  setProcedureDentists,
  uniqueName,
  uniquePhone,
} from './support/api';
import { formatTimeLabel } from './support/dates';
import {
  selectDayInPicker,
  selectDentistInPicker,
  selectProcedureInPicker,
  selectSlotCriteria,
} from './support/ui';

test('CP-RF01-01: hides the booked 10:00 slot and keeps the other free slots', async ({
  api,
  page,
}) => {
  const target = await findSlot(api, { preferredTime: '10:00' });
  await bookPublic(api, target, {
    name: uniqueName('Paciente RF01'),
    phone: uniquePhone(),
  });

  await page.goto('/agendar');
  await selectSlotCriteria(page, target);

  const availability = await getAvailability(
    api,
    target.dentist.id,
    target.procedure.id,
    target.date,
  );
  const otherTime = availability.slots.find((time) => time !== '10:00');
  expect(otherTime).toBeDefined();

  await expect(
    page.getByRole('radio', { name: formatTimeLabel(otherTime as string), exact: true }),
  ).toBeVisible();
  await expect(page.getByRole('radio', { name: '10:00 AM', exact: true })).toHaveCount(0);
});

test('CP-RF01-02: warns when the dentist has no schedule that day and lets the user choose another one', async ({
  api,
  page,
}) => {
  const target = await findSlot(api);
  const { token } = await loginApi(api, DEMO_AUXILIAR.email, DEMO_AUXILIAR.password);
  // The plan's precondition is a dentist without a schedule *on the chosen day*, not a
  // dentist without any schedule: an empty creation inherits the clinic hours, so it
  // would always have slots. A single window on another open day keeps the dentist
  // bookable in the picker and empty on the day this case selects.
  const isoWeekday = ((new Date(`${target.date}T00:00:00Z`).getUTCDay() + 6) % 7) + 1;
  const otherWeekday = isoWeekday === 1 ? 3 : 1; // Wednesday when the slot falls on a Monday
  const otherDayDentist = await registerDentist(
    api,
    token,
    uniqueName('Dr. E2E Otro Día'),
    'Odontología E2E',
    [{ dayOfWeek: otherWeekday, start: '09:00', end: '10:00' }],
  );
  // The procedure must be performed by both dentists so the picker offers the one that
  // does not work that day and then the original dentist again.
  await setProcedureDentists(api, token, target.procedure.id, [
    target.dentist.id,
    otherDayDentist.id,
  ]);

  await page.goto('/agendar');
  await selectProcedureInPicker(page, target.procedure);
  await selectDentistInPicker(page, otherDayDentist);
  await selectDayInPicker(page, target.date);

  await expect(
    page.getByText('No hay horarios disponibles este día. Prueba con otro día.'),
  ).toBeVisible();

  await selectDentistInPicker(page, target.dentist);
  await expect(
    page.getByRole('radio', { name: formatTimeLabel(target.time), exact: true }),
  ).toBeVisible();
});
