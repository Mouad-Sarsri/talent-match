import { Role } from './enums';

export interface User {
  id: string;
  email: string;
  role: Role;
  firstName: string | null;
  lastName: string | null;
  candidateId: string | null;
  recruiterId: string | null;
  companyId: string | null;
}

export interface SyncResponse {
  user: User;
  created: boolean;
  tokenRefreshRequired: boolean;
}

export interface UpdateProfileRequest {
  firstName: string;
  lastName: string;
}

export interface AdminUser {
  id: string;
  email: string;
  role: Role;
  firstName: string | null;
  lastName: string | null;
  enabled: boolean;
  createdAt: string;
}
