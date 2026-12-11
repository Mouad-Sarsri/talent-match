import { Application, RecruiterApplication, ScoreDetails } from '../models/application.model';

type Raw = Record<string, unknown> | null | undefined;

/** Lit une clé en camelCase ou snake_case : le détail du score vient tel quel du service ML (snake_case). */
function pick(obj: Raw, camel: string, snake: string): unknown {
  return obj?.[camel] ?? obj?.[snake];
}

const num = (v: unknown): number | null => (typeof v === 'number' ? v : null);
const list = (v: unknown): string[] => (Array.isArray(v) ? v.filter((x): x is string => typeof x === 'string') : []);

export function toScoreDetails(raw: Raw): ScoreDetails | null {
  if (!raw || typeof raw['score'] !== 'number') {
    return null;
  }
  const semantic = raw['semantic'] as Raw;
  const skills = raw['skills'] as Raw;
  const experience = raw['experience'] as Raw;
  return {
    score: raw['score'] as number,
    semanticScore: num(semantic?.['score']),
    skillsScore: num(skills?.['score']),
    experienceScore: num(experience?.['score']),
    matchedRequired: list(pick(skills, 'matchedRequired', 'matched_required')),
    missingRequired: list(pick(skills, 'missingRequired', 'missing_required')),
    matchedNiceToHave: list(pick(skills, 'matchedNiceToHave', 'matched_nice_to_have')),
    missingNiceToHave: list(pick(skills, 'missingNiceToHave', 'missing_nice_to_have')),
    candidateYears: num(pick(experience, 'candidateYears', 'candidate_years')),
    requiredYears: num(pick(experience, 'requiredYears', 'required_years')),
    weights: (raw['weights'] as Record<string, number> | null) ?? {},
  };
}

/** Remplace scoreDetails (JSON brut) par sa version typée. */
export function withScoreDetails<T extends { scoreDetails: unknown }>(item: T): Omit<T, 'scoreDetails'> & { scoreDetails: ScoreDetails | null } {
  return { ...item, scoreDetails: toScoreDetails(item.scoreDetails as Raw) };
}

export const toApplication = (raw: unknown): Application => withScoreDetails(raw as Application & { scoreDetails: unknown }) as Application;
export const toRecruiterApplication = (raw: unknown): RecruiterApplication =>
  withScoreDetails(raw as RecruiterApplication & { scoreDetails: unknown }) as RecruiterApplication;
