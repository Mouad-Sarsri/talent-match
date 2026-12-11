import { RequestStatus } from './enums';

export interface RecruiterRequestPayload {
  companyName: string;
  jobTitle: string;
  companyWebsite: string | null;
}

export interface RecruiterRequest {
  id: string;
  userId: string;
  email: string;
  companyName: string;
  jobTitle: string;
  companyWebsite: string | null;
  status: RequestStatus;
  reviewNote: string | null;
  createdAt: string;
  reviewedAt: string | null;
}
