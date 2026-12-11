export type Role = 'CANDIDATE' | 'RECRUITER' | 'ADMIN';
export type ContractType = 'CDI' | 'CDD' | 'STAGE' | 'ALTERNANCE' | 'FREELANCE';
export type OfferStatus = 'OPEN' | 'CLOSED';
export type ApplicationStatus = 'SUBMITTED' | 'VIEWED' | 'INTERVIEW' | 'REJECTED' | 'ACCEPTED';
export type ParsingStatus = 'PENDING' | 'DONE' | 'FAILED';
export type SkillSource = 'EXTRACTED' | 'MANUAL';
export type RequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export const CONTRACT_TYPES: readonly ContractType[] = ['CDI', 'CDD', 'STAGE', 'ALTERNANCE', 'FREELANCE'];
export const ROLES: readonly Role[] = ['CANDIDATE', 'RECRUITER', 'ADMIN'];
export const REQUEST_STATUSES: readonly RequestStatus[] = ['PENDING', 'APPROVED', 'REJECTED'];

/** Transitions autorisées par le backend (ApplicationStatus.allowedNext) : sert à n'afficher que les choix valides. */
export const NEXT_APPLICATION_STATUSES: Record<ApplicationStatus, readonly ApplicationStatus[]> = {
  SUBMITTED: ['VIEWED', 'INTERVIEW', 'REJECTED'],
  VIEWED: ['INTERVIEW', 'REJECTED'],
  INTERVIEW: ['ACCEPTED', 'REJECTED'],
  REJECTED: [],
  ACCEPTED: [],
};
