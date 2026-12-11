import { Pipe, PipeTransform } from '@angular/core';

const LABELS = {
  contract: { CDI: 'CDI', CDD: 'CDD', STAGE: 'Stage', ALTERNANCE: 'Alternance', FREELANCE: 'Freelance' },
  application: {
    SUBMITTED: 'Envoyée',
    VIEWED: 'Consultée',
    INTERVIEW: 'Entretien',
    REJECTED: 'Refusée',
    ACCEPTED: 'Acceptée',
  },
  offer: { OPEN: 'Ouverte', CLOSED: 'Clôturée' },
  role: { CANDIDATE: 'Candidat', RECRUITER: 'Recruteur', ADMIN: 'Administrateur' },
  request: { PENDING: 'En attente', APPROVED: 'Approuvée', REJECTED: 'Refusée' },
} as const;

export type LabelKind = keyof typeof LABELS;

/** Libellés français des valeurs d'énumération du backend : `{{ offer.contractType | label:'contract' }}`. */
@Pipe({ name: 'label' })
export class LabelPipe implements PipeTransform {
  transform(value: string | null | undefined, kind: LabelKind): string {
    if (!value) {
      return '';
    }
    return (LABELS[kind] as Record<string, string>)[value] ?? value;
  }
}
