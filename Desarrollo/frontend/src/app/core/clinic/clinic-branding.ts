/**
 * Brand of the clinic this host serves (S7).
 *
 * `branding.primaryColor` reaches the theme through one decision, measured here and not
 * inside a component: the palette of `styles.css` is monochrome and every pair in it
 * clears WCAG AA, so a clinic colour is accepted only when it clears the same bar
 * against white. A colour that misses it — or no colour at all — leaves the palette in
 * place, which is why this module never needs to know a palette value.
 *
 * Contract: `clinic-branding.spec.ts`.
 */

/** WCAG 2.x AA threshold for normal text: the bar a clinic colour must clear. */
export const MIN_CLINIC_CONTRAST = 4.5;

/** Custom property written on `:root`; `styles.css` feeds `--primary` from it. */
export const CLINIC_PRIMARY_PROPERTY = '--clinic-primary';

/** Product name the app ships with, and the whole of the neutral brand. */
export const PRODUCT_NAME = 'AgendaPro';

/**
 * Static brand of `index.html` (S7), written there by hand because the HTML cannot import
 * it. The clinic name replaces it once the configuration arrives; a crawler that does not
 * run JS keeps this neutral one (accepted SEO impact, §6.2).
 */
export const NEUTRAL_TITLE = PRODUCT_NAME;

/** Static description of `index.html`, naming no clinic (S7). */
export const NEUTRAL_DESCRIPTION = 'Agenda tu cita en línea y recibe el recordatorio por WhatsApp.';

/** Page title of a clinic host: the clinic names the page, the product closes it. */
export function clinicTitle(clinicName: string): string {
  return `${clinicName} · ${PRODUCT_NAME}`;
}

/** The product suffix every route title in the router carries (`Agendar cita · AgendaPro`). */
const PRODUCT_SUFFIX = ` · ${PRODUCT_NAME}`;

/**
 * What a route title says about the page, without the product name: `Tu cita`. A title that
 * is only the product (`AgendaPro`, the landing route) has no label of its own, and neither
 * has an untitled route.
 */
export function routeLabel(routeTitle: string | null | undefined): string | null {
  const title = routeTitle?.trim() ?? '';
  const label = title.endsWith(PRODUCT_SUFFIX)
    ? title.slice(0, -PRODUCT_SUFFIX.length).trim()
    : title;
  return label && label !== PRODUCT_NAME ? label : null;
}

/**
 * Title of the tab (S7): the route the visitor is on, the clinic of the host and the product,
 * each once. A host with no clinic keeps the neutral product name, so no clinic's name —
 * Villadent's included — can ever appear on another host. This is the only place the tab is
 * named: `ClinicTitleStrategy` writes it on every navigation and whenever the clinic arrives.
 */
export function pageTitle(
  routeTitle: string | null | undefined,
  clinicName: string | null | undefined,
): string {
  const label = routeLabel(routeTitle);
  const brand = clinicName ? clinicTitle(clinicName) : NEUTRAL_TITLE;
  return label ? `${label} · ${brand}` : brand;
}

type Rgb = readonly [number, number, number];

/** `#rgb` and `#rrggbb`: the two shapes the API sends (`"primaryColor": "#0E7490"`). */
const HEX_COLOR = /^#([0-9a-f]{3}|[0-9a-f]{6})$/i;

/** Parses a hex colour; anything else (named colours, `rgb()`, junk) is no colour. */
export function parseHexColor(color: string | null | undefined): Rgb | null {
  const value = color?.trim() ?? '';
  const match = HEX_COLOR.exec(value);
  if (!match) return null;
  const digits = match[1].length === 3 ? [...match[1]].map((digit) => digit + digit).join('') : match[1];
  return [
    Number.parseInt(digits.slice(0, 2), 16),
    Number.parseInt(digits.slice(2, 4), 16),
    Number.parseInt(digits.slice(4, 6), 16),
  ];
}

/** WCAG 2.x relative luminance: linearise each channel, then weight them. */
function relativeLuminance([red, green, blue]: Rgb): number {
  const [r, g, b] = [red, green, blue].map((channel) => {
    const value = channel / 255;
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

/** Contrast of a colour against white; `null` when the value is not a hex colour. */
export function contrastAgainstWhite(color: string | null | undefined): number | null {
  const rgb = parseHexColor(color);
  if (!rgb) return null;
  // White has the maximum luminance (1), so the other side needs no measurement.
  return 1.05 / (relativeLuminance(rgb) + 0.05);
}

/**
 * The clinic colour in a stable shape (lowercase `#rrggbb`), or `null` when it must not
 * replace the palette. `/10` badge tints and `--primary-foreground` are built from
 * `--primary`, so the same threshold covers them: white on the accepted fill is exactly
 * the measured ratio.
 */
export function clinicPrimaryColor(primaryColor: string | null | undefined): string | null {
  const rgb = parseHexColor(primaryColor);
  const contrast = contrastAgainstWhite(primaryColor);
  if (!rgb || contrast === null || contrast < MIN_CLINIC_CONTRAST) return null;
  return `#${rgb.map((channel) => channel.toString(16).padStart(2, '0')).join('')}`;
}

/**
 * Writes the clinic colour on the document root, or removes a previous one, so a clinic
 * with no colour of its own never inherits the palette of the previous one.
 */
export function applyClinicPrimaryColor(
  root: HTMLElement,
  primaryColor: string | null | undefined,
): string | null {
  const color = clinicPrimaryColor(primaryColor);
  if (color) root.style.setProperty(CLINIC_PRIMARY_PROPERTY, color);
  else root.style.removeProperty(CLINIC_PRIMARY_PROPERTY);
  return color;
}

/** Custom property of the clinic's accent surface (light theme only). */
export const CLINIC_ACCENT_PROPERTY = '--clinic-accent';

/** Custom property of the text the accent surface carries. */
export const CLINIC_ACCENT_FOREGROUND_PROPERTY = '--clinic-accent-foreground';

/** The palette's ink (`--p-ink` in `styles.css`), the dark foreground of a light accent. */
const INK = '#171717';

/** WCAG 2.x contrast between two hex colours; `null` when either is not a colour. */
export function contrastBetween(a: string, b: string): number | null {
  const first = parseHexColor(a);
  const second = parseHexColor(b);
  if (!first || !second) return null;
  const [lighter, darker] =
    relativeLuminance(first) >= relativeLuminance(second)
      ? [relativeLuminance(first), relativeLuminance(second)]
      : [relativeLuminance(second), relativeLuminance(first)];
  return (lighter + 0.05) / (darker + 0.05);
}

/** The accent to paint and the text colour that keeps it readable. */
export interface ClinicAccent {
  color: string;
  foreground: string;
}

function stableHex(rgb: Rgb): string {
  return `#${rgb.map((channel) => channel.toString(16).padStart(2, '0')).join('')}`;
}

/**
 * The accent in a stable shape with its foreground, or `null` when it must not replace
 * the palette. The accent is a surface (`--accent`), so the decision is a pair: it is
 * accepted only when white or the palette's ink reaches AA on it, and the one that does
 * is written as `--accent-foreground`. `#767676` clears AA against white and is rejected
 * against ink; the caller gets whichever side wins.
 */
export function clinicAccentColor(accent: string | null | undefined): ClinicAccent | null {
  const rgb = parseHexColor(accent);
  if (!rgb) return null;
  const color = stableHex(rgb);
  const onWhite = contrastAgainstWhite(color);
  const onInk = contrastBetween(color, INK);
  if (onWhite === null || onInk === null) return null;
  const foreground = onInk >= onWhite ? INK : '#ffffff';
  const contrast = Math.max(onWhite, onInk);
  if (contrast < MIN_CLINIC_CONTRAST) return null;
  return { color, foreground };
}

/**
 * Writes the accent and its foreground on the document root, or removes a previous pair,
 * so a clinic with no accent never inherits the one of the previous clinic. The dark theme
 * does not read these properties: it keeps the palette's own accent on purpose.
 */
export function applyClinicAccentColor(
  root: HTMLElement,
  accent: string | null | undefined,
): ClinicAccent | null {
  const applied = clinicAccentColor(accent);
  if (applied) {
    root.style.setProperty(CLINIC_ACCENT_PROPERTY, applied.color);
    root.style.setProperty(CLINIC_ACCENT_FOREGROUND_PROPERTY, applied.foreground);
  } else {
    root.style.removeProperty(CLINIC_ACCENT_PROPERTY);
    root.style.removeProperty(CLINIC_ACCENT_FOREGROUND_PROPERTY);
  }
  return applied;
}
