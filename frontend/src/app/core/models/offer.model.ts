import { ContractType, OfferStatus } from './enums';

export interface OfferSkill {
  name: string;
  mandatory: boolean;
}

export interface Offer {
  id: string;
  companyId: string;
  companyName: string | null;
  title: string;
  description: string;
  location: string | null;
  contractType: ContractType;
  salaryMin: number | null;
  salaryMax: number | null;
  minYearsExperience: number | null;
  status: OfferStatus;
  skills: OfferSkill[];
  embeddingReady: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface OfferRequest {
  title: string;
  description: string;
  location: string | null;
  contractType: ContractType;
  salaryMin: number | null;
  salaryMax: number | null;
  minYearsExperience: number | null;
  skills: OfferSkill[];
}

export interface OfferFilter {
  keyword?: string;
  location?: string;
  contractType?: ContractType | '';
}

export interface SkillSuggestion {
  name: string;
  category: string;
  mentions: number;
}

export interface RecommendedOffer {
  offerId: string;
  title: string;
  companyName: string | null;
  score: number;
  matchedSkills: string[];
  missingRequiredSkills: string[];
}
