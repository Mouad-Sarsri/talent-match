import { ApplicationStatus, OfferStatus, Role } from './enums';

export interface CandidateStats {
  totalApplications: number;
  activeApplications: number;
  averageScore: number | null;
  applicationsByStatus: Partial<Record<ApplicationStatus, number>>;
}

export interface RecruiterStats {
  activeOffers: number;
  totalOffers: number;
  totalApplications: number;
  averageScore: number | null;
  applicationsByStatus: Partial<Record<ApplicationStatus, number>>;
}

export interface RecruiterOfferRow {
  offerId: string;
  title: string;
  status: OfferStatus;
  createdAt: string;
  applicationCount: number;
}

export interface AdminStats {
  usersByRole: Partial<Record<Role, number>>;
  totalCompanies: number;
  offersByStatus: Partial<Record<OfferStatus, number>>;
  applications: {
    total: number;
    byStatus: Partial<Record<ApplicationStatus, number>>;
    averageScore: number | null;
  };
}
