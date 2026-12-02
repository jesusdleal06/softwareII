/**
 * Moves focus to the first field the form marked invalid, after Angular has painted
 * the errors. A submit that only announces the message with `role="alert"` leaves the
 * keyboard user at the button; this puts them on the field to fix.
 */
export function focusFirstInvalid(host: HTMLElement): void {
  setTimeout(() => {
    host.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
  });
}
