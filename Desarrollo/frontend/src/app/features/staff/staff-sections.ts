import { Role } from '../../core/models';

export type StaffSectionId =
  | 'agenda'
  | 'mi-agenda'
  | 'reportes'
  | 'procedimientos'
  | 'personal'
  | 'configuracion'
  | 'mi-perfil';

export interface StaffSection {
  id: StaffSectionId;
  href: string;
  label: string;
  roles: readonly Role[];
}

/** Staff panel screens and the roles allowed in each (prototype `RUTAS_PANEL`). */
export const STAFF_SECTIONS: readonly StaffSection[] = [
  { id: 'agenda', href: '/panel/agenda', label: 'Agenda', roles: ['Auxiliar administrativa'] },
  { id: 'mi-agenda', href: '/panel/mi-agenda', label: 'Mi agenda', roles: ['Odontóloga'] },
  { id: 'reportes', href: '/panel/reportes', label: 'Reportes', roles: ['Auxiliar administrativa'] },
  {
    id: 'procedimientos',
    href: '/panel/procedimientos',
    label: 'Procedimientos',
    roles: ['Auxiliar administrativa'],
  },
  { id: 'personal', href: '/panel/personal', label: 'Personal', roles: ['Auxiliar administrativa'] },
  // S8: the clinic's own screen belongs to the auxiliary and lives in her menu, not
  // only at its URL; the route reads its roles from here so the rule has one home.
  {
    id: 'configuracion',
    href: '/panel/configuracion',
    label: 'Configuración de la clínica',
    roles: ['Auxiliar administrativa'],
  },
  // RF11: both clinic roles own a profile; the route dispatches to the one of the role.
  {
    id: 'mi-perfil',
    href: '/panel/mi-perfil',
    label: 'Mi perfil',
    roles: ['Auxiliar administrativa', 'Odontóloga'],
  },
];

export function sectionRoles(id: StaffSectionId): readonly Role[] {
  return STAFF_SECTIONS.find((s) => s.id === id)?.roles ?? [];
}
