import { ParsingStatus, SkillSource } from './enums';

export interface CvSkill {
  name: string;
  category: string;
  mentions: number;
  source: SkillSource;
}

export interface CvExperience {
  jobTitle: string | null;
  companyName: string | null;
  /** AAAA ou AAAA-MM. */
  startDate: string | null;
  endDate: string | null;
  current: boolean;
  description: string | null;
}

export interface CvEducation {
  degree: string | null;
  institution: string | null;
  startYear: number | null;
  endYear: number | null;
}

export interface Cv {
  id: string;
  fileName: string;
  status: ParsingStatus;
  uploadedAt: string;
  parsedAt: string | null;
  fullName: string | null;
  email: string | null;
  phone: string | null;
  linkedinUrl: string | null;
  githubUrl: string | null;
  educationLevel: string | null;
  languages: string[];
  yearsExperience: number | null;
  skills: CvSkill[];
  experiences: CvExperience[];
  educations: CvEducation[];
  warnings: string[];
  parsingError: string | null;
  current: boolean;
  confirmed: boolean;
  confirmedAt: string | null;
}

/** Corps de PUT /cv/me : remplace l'ensemble des listes. */
export interface CvUpdateRequest {
  fullName: string | null;
  email: string | null;
  phone: string | null;
  linkedinUrl: string | null;
  githubUrl: string | null;
  educationLevel: string | null;
  languages: string[];
  yearsExperience: number | null;
  skills: { name: string; category: string | null }[];
  experiences: CvExperience[];
  educations: CvEducation[];
}
