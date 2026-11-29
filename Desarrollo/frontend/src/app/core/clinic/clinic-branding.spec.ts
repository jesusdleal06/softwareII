import { describe, expect, it } from 'vitest';
import {
  applyClinicPrimaryColor,
  CLINIC_PRIMARY_PROPERTY,
  clinicPrimaryColor,
  clinicTitle,
  contrastAgainstWhite,
  MIN_CLINIC_CONTRAST,
  NEUTRAL_DESCRIPTION,
  NEUTRAL_TITLE,
  parseHexColor,
  PRODUCT_NAME,
} from './clinic-branding';

/**
 * S7: «Si el color no cumple contraste WCAG AA contra blanco, se usa la paleta por
 * defecto.» The decision is a pure function so it is measured here, not inside a
 * component: `#767676` is the classic 4.5:1 grey on white and `#777777` the step below it.
 */
describe('clinic branding', () => {
  const AA_GREY = '#767676';
  const BELOW_AA_GREY = '#777777';

  it('parses the hex colours the API sends and rejects anything else', () => {
    expect(parseHexColor('#0f766e')).toEqual([15, 118, 110]);
    expect(parseHexColor('  #0F766E ')).toEqual([15, 118, 110]);
    expect(parseHexColor('#fff')).toEqual([255, 255, 255]);
    expect(parseHexColor('teal')).toBeNull();
    expect(parseHexColor('#12345')).toBeNull();
    expect(parseHexColor('#0f766')).toBeNull();
    expect(parseHexColor('')).toBeNull();
    expect(parseHexColor(null)).toBeNull();
  });

  it('measures the WCAG 2.x contrast the colour reaches against white', () => {
    expect(contrastAgainstWhite('#000000')).toBeCloseTo(21, 5);
    expect(contrastAgainstWhite('#ffffff')).toBeCloseTo(1, 5);
    expect(contrastAgainstWhite(AA_GREY)).toBeGreaterThanOrEqual(MIN_CLINIC_CONTRAST);
    expect(contrastAgainstWhite(BELOW_AA_GREY)).toBeLessThan(MIN_CLINIC_CONTRAST);
    expect(contrastAgainstWhite('teal')).toBeNull();
  });

  it('feeds the palette with a clinic colour that clears AA, in a stable shape', () => {
    expect(MIN_CLINIC_CONTRAST).toBe(4.5);
    expect(clinicPrimaryColor('#0F766E')).toBe('#0f766e');
    expect(clinicPrimaryColor(AA_GREY)).toBe(AA_GREY);
  });

  it('keeps the default palette when the colour misses AA, is missing or is not a colour', () => {
    // Yellow, white and the grey one step under the threshold all fail against white.
    expect(clinicPrimaryColor('#facc15')).toBeNull();
    expect(clinicPrimaryColor('#ffffff')).toBeNull();
    expect(clinicPrimaryColor(BELOW_AA_GREY)).toBeNull();
    expect(clinicPrimaryColor('teal')).toBeNull();
    expect(clinicPrimaryColor(null)).toBeNull();
    expect(clinicPrimaryColor(undefined)).toBeNull();
  });

  it('writes the accepted colour on :root and removes it again when it must not apply', () => {
    const root = document.createElement('div');

    expect(applyClinicPrimaryColor(root, '#0f766e')).toBe('#0f766e');
    expect(root.style.getPropertyValue(CLINIC_PRIMARY_PROPERTY)).toBe('#0f766e');

    // A later clinic (or a rejected colour) must never leave the previous one behind.
    expect(applyClinicPrimaryColor(root, '#facc15')).toBeNull();
    expect(root.style.getPropertyValue(CLINIC_PRIMARY_PROPERTY)).toBe('');

    applyClinicPrimaryColor(root, '#0f766e');
    expect(applyClinicPrimaryColor(root, null)).toBeNull();
    expect(root.style.getPropertyValue(CLINIC_PRIMARY_PROPERTY)).toBe('');
  });

  it('names the page after the clinic and keeps the product name', () => {
    expect(PRODUCT_NAME).toBe('AgendaPro');
    expect(clinicTitle('Centro Odontológico Villadent')).toBe('Centro Odontológico Villadent · AgendaPro');
    expect(NEUTRAL_TITLE).toBe('AgendaPro');
    // The neutral description names no clinic: it is what a crawler without JS sees.
    expect(NEUTRAL_DESCRIPTION).not.toMatch(/villadent/i);
  });
});
