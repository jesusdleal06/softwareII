# Booking confirmation reminder (RF05 extension)

An informational WhatsApp confirmation is sent every time an appointment is booked or
rescheduled, in addition to the existing day-before reminder. This document is the spec
for that change across backend and frontend.

> **Requirement change.** The current test plan states one reminder per appointment
> (`CP-RF05-05` "ninguna lo recibe dos veces", `CP-RF05-06` "una sola vez: no queda otro
> envío programado") and `docs/development-prompt.md` §97 says the same. This spec adds a
> second message, so the plan must be rewritten (section 12) and a change-control row
> recorded before the code lands. Do not edit the matrix (section 13) or the results
> report (section 14).

## Why

Today `ScheduleReminderService.schedule()` creates exactly one reminder: the day-before
(or same-day) reminder. When the reminder time is already in the past at booking it is
sent immediately; otherwise it waits for the scheduler. The clinic wants the patient to
also receive an immediate confirmation that the appointment was just booked, so the
patient does not have to wait until the day before for the first contact.

The confirmation is **informational only** ("acabas de agendar tu cita"). It carries no
manage link and no management button: the manage link still travels only in the day-before
reminder, as `CP-RF06-05` requires. Keeping the link out of the confirmation also avoids
rotating the manage token (see `ManageLinkIssuer.issue()`), which would invalidate the link
the other message already delivered.

## Behavior

`ScheduleReminderService.schedule(appointmentId)` is the single shared entry point for:

- `BookAppointmentService.book()` — a new booking.
- `RescheduleStaffAppointmentService.reschedule(...)` — staff reschedule.
- `ManageAppointmentService.reschedule(token, ...)` — patient reschedule from the link.

Because all three call the same method, creating both reminders there makes the
confirmation fire on booking **and** on both reschedule paths without new wiring.

On every call `schedule()` must:

1. Resolve `now` from the injected `Clock` and the clinic policy zone.
2. If the appointment is missing, inactive or not in the future: cancel every pending
   reminder of the appointment and stop.
3. Cancel **all** pending reminders of the appointment (both kinds) and `flush()`, so the
   partial unique index sees the cancelled rows before new ones are inserted.
4. Create a `CONFIRMACION` reminder with `scheduledFor = now`; it is due immediately and is
   dispatched after commit through `afterCommit` + `ReminderDispatcher`.
5. Create a `RECORDATORIO` reminder only when its due time is still in the future. If that
   time already passed (for example an appointment later today whose reminder window
   passed), create only the confirmation so the patient does not receive two messages back
   to back.

Cancelling, marking attended or no-show cancels both kinds through the existing
`CancelReminderService` (already called by `ChangeAppointmentStatusService` and
`ManageAppointmentService.cancel`).

### Edge rules

- **Same-day appointment, reminder window already passed:** confirmation only, no reminder.
- **Reschedule:** a fresh confirmation and a fresh day-before reminder for the new date;
  the previous pending reminders are cancelled first.
- **Cancelled appointment:** both kinds cancelled (`CP-RF05-03` unchanged).

## Domain model

- New enum `ReminderKind { CONFIRMACION, RECORDATORIO }` in the reminders domain.
- `Reminder` gains a `kind` field. Factory `Reminder.scheduled(appointmentId, kind,
  scheduledFor)`; existing `sent`, `failed`, `cancelled`, `isDue` unchanged.
- `ReminderRepository` / `ReminderPersistenceAdapter`: replace the single-result
  `findProgrammedByAppointmentId` with a list of pending reminders per appointment (or a
  per-kind lookup), since two kinds can be pending at once.
- `ReminderDeliveryService` branches on `kind`:
  - `CONFIRMACION`: no `ManageLinkIssuer.issue()`, no URL button; uses the confirmation
    template.
  - `RECORDATORIO`: unchanged — issues the manage link and uses the reminder template.
- `ReminderMessage` carries the kind (and may carry nullable link fields) so the sender
  picks the template and decides whether to include the button.

## Persistence (Flyway V24 — next free version)

- `recordatorios`: add `tipo VARCHAR NOT NULL DEFAULT 'RECORDATORIO'`.
- Replace the unique index `recordatorios_programado_unico (id_cita) WHERE
  estado_envio = 'PROGRAMADO'` with `(id_cita, tipo) WHERE estado_envio = 'PROGRAMADO'`,
  so one confirmation and one reminder may be pending per appointment.
- `credenciales_whatsapp`: add `plantilla_confirmacion VARCHAR(120)` (nullable; required by
  the platform form when saving credentials, matching `plantilla_recordatorio`).
- Update `ReminderJpaEntity` and `ReminderPersistenceMapper` (both directions) for `tipo`.

Take the next free migration number on the latest `origin/main` right before committing
(per the root `CLAUDE.md` Git workflow).

## WhatsApp credentials and template

The per-clinic template selection now covers a third template:

- `WhatsAppCredentials` and `ClinicWhatsAppCredentials`: add `confirmationTemplate`.
- `GetClinicWhatsAppCredentialsService.decrypt(...)`: propagate the new field.
- `SaveClinicWhatsAppCredentialsService` plus its `SaveClinicWhatsAppCredentialsCommand`
  and `ClinicWhatsAppCredentialsResult`: validate `confirmationTemplate` (required, <=100)
  and persist it.
- `ClinicWhatsAppRequest` / `ClinicWhatsAppResponse` and `ClinicWebMapper`: map the field.
- Persistence paths: `PlatformClinicJdbcAdapter.saveCredentials` (raw SQL upsert),
  `CredencialesWhatsappJpaEntity`, `ClinicPersistenceMapper.updateCredentials`.
- `DemoClinicSeeder`: seed a confirmation template (for example `confirmacion_demo`).
- `WhatsAppReminderSender.send(...)`: choose `confirmationTemplate` for `CONFIRMACION` and
  `reminderTemplate` for `RECORDATORIO`. The confirmation payload has no URL button.

## Frontend

- `core/api/api.types.ts`: add `confirmationTemplate` to `ClinicWhatsAppPayload` and
  `ClinicWhatsAppDto`.
- `features/platform/components/clinic-whatsapp-form.ts`: new field, validation
  (required, <=100) and payload; placeholder `confirmacion_cita`.
- `features/platform/pages/platform-clinics-page.ts`: `credentialsLine` mentions the
  confirmation template.
- Patient-facing copy: `features/public/components/booking-flow.ts` (step 3 and success
  view) and `features/public/components/appointment-actions.ts` reflect "immediate
  confirmation + day-before reminder". `landing-page.ts` if it promises a single message.

## Tests (write first, named with the case ID)

Backend unit (JUnit 5 + Mockito):

- `ScheduleReminderServiceTest`: booking creates a confirmation and a reminder with the
  right kinds; reschedule recreates both; a passed reminder window creates only the
  confirmation; the confirmation is dispatched after commit.
- `SimpleReminderServicesTest` (CancelReminder): cancels both pending kinds.
- `ReminderDeliveryServiceTest`: confirmation skips the manage-link issue and uses the
  confirmation template; reminder keeps the link.
- `ClinicReminderTimesTest`: reminder times per clinic timezone still hold.

Backend integration (Spring Boot Test + MockMvc + Testcontainers, never H2):

- Booking persists two rows with the correct `tipo`.
- The `(id_cita, tipo)` partial unique index allows both pending and blocks a duplicate of
  the same kind.
- Cancelling an appointment leaves zero pending reminders.

Frontend (Vitest): `clinic-whatsapp-form.spec.ts`, `platform-clinics-page.spec.ts`,
`core/api/clinic-api.spec.ts`, and the booking/appointment copy specs.

E2E: check `shared/e2e/E2eManageLinkController` and `Desarrollo/e2e/run.sh` for reminder
count assumptions; Playwright is added when the first E2E case is due.

Exit criteria: at least 70 % branch coverage on reminder rules; only fictitious patient data.

## Verification

- Backend: `./gradlew check` in `Desarrollo/backend`.
- Frontend: `pnpm test --watch=false && pnpm build && pnpm verify:csp` in
  `Desarrollo/frontend`.
- E2E: `Desarrollo/e2e/run.sh` when the suite exists.

## Cases to add or rewrite

| Case | Level | Expectation |
| --- | --- | --- |
| `CP-RF05-05` (rewrite) | U | 11:30 appt gets a confirmation at booking and the day-before reminder at 18:00; a 14:00 appt gets a confirmation at booking and the same-day reminder at 08:00. Reword so the "twice" prohibition refers to the same message type, not to the two distinct messages. |
| `CP-RF05-06` (rewrite) | I | When the reminder time already passed, the confirmation is sent immediately and no day-before reminder is scheduled. |
| `CP-RF05-07` (new) | U/I | Booking sends an informational confirmation immediately, with no manage link. |
| `CP-RF05-08` (new) | U/I | Rescheduling sends a new confirmation and a new day-before reminder; both old pending reminders are cancelled first. |
