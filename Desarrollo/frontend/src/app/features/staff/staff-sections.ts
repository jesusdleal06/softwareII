import { Role } from '../../core/models';

export type StaffSectionId =
  | 'agenda'
  | 'mi-agenda'
  | 'reportes'
  | 'procedimientos'
  | 'personal'
  | 'configuracion'
  | 'mi-perfil';

/**
 * Where the header paints a section: the bar of working sections, or the account menu
 * behind the avatar. Both keep their roles here, next to the entry, so a screen and its
 * guard cannot disagree about who may open it.
 */
export type StaffSectionArea = 'nav' | 'menu';

export interface StaffSection {
  id: StaffSectionId;
  href: string;
  label: string;
  area: StaffSectionArea;
  roles: readonly Role[];
}

/** Staff panel screens and the roles allowed in each (prototype `RUTAS_PANEL`). */
export const STAFF_SECTIONS: readonly StaffSection[] = [
  { id: 'agenda', href: '/panel/agenda', label: 'Agenda', area: 'nav', roles: ['Auxiliar administrativa'] },
  { id: 'mi-agenda', href: '/panel/mi-agenda', label: 'Mi agenda', area: 'nav', roles: ['Odontóloga'] },
  { id: 'reportes', href: '/panel/reportes', label: 'Reportes', area: 'nav', roles: ['Auxiliar administrativa'] },
  {
    id: 'procedimientos',
    href: '/panel/procedimientos',
    label: 'Procedimientos',
    area: 'nav',
    roles: ['Auxiliar administrativa'],
  },
  { id: 'personal', href: '/panel/personal', label: 'Personal', area: 'nav', roles: ['Auxiliar administrativa'] },
  // RF11: both clinic roles own a profile; the route dispatches to the one of the role.
  // It belongs to the account menu, not to the bar of working sections.
  {
    id: 'mi-perfil',
    href: '/panel/mi-perfil',
    label: 'Mi perfil',
    area: 'menu',
    roles: ['Auxiliar administrativa', 'Odontóloga'],
  },
  // S8: the clinic's own screen belongs to the auxiliary and lives in her account menu,
  // not only at its URL; the route reads its roles from here so the rule has one home.
  {
    id: 'configuracion',
    href: '/panel/configuracion',
    label: 'Configuración de la clínica',
    area: 'menu',
    roles: ['Auxiliar administrativa'],
  },
];

export function sectionRoles(id: StaffSectionId): readonly Role[] {
  return STAFF_SECTIONS.find((s) => s.id === id)?.roles ?? [];
}

/** Entries one role sees in a given area, in the order the header paints them. */
export function sectionsFor(role: Role | undefined, area: StaffSectionArea): StaffSection[] {
  return role ? STAFF_SECTIONS.filter((s) => s.area === area && s.roles.includes(role)) : [];
}
