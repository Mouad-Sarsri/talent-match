import { ApplicationStatus } from './enums';

export interface ScoreDetails {
  score: number;
  semanticScore: number | null;
  skillsScore: number | null;
  experienceScore: number | null;
  matchedRequired: string[];
  missingRequired: string[];
  matchedNiceToHave: string[];
  missingNiceToHave: string[];
  candidateYears: number | null;
  requiredYears: number | null;
  weights: Record<string, number>;
}

export interface Application {
  id: string;
  offerId: string;
  offerTitle: string | null;
  companyName: string | null;
  status: ApplicationStatus;
  matchingScore: number | null;
  scoreDetails: ScoreDetails | null;
  appliedAt: string;
  updatedAt: string;
}

export interface RecruiterApplication {
  id: string;
  candidateId: string;
  candidateName: string | null;
  candidateEmail: string | null;
  yearsExperience: number | null;
  skills: string[];
  status: ApplicationStatus;
  matchingScore: number | null;
  scoreDetails: ScoreDetails | null;
  appliedAt: string;
}

export interface RescoreResponse {
  rescored: number;
  skipped: number;
}
