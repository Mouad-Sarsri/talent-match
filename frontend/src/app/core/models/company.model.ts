export interface Company {
  id: string;
  name: string;
  description: string | null;
  sector: string | null;
  website: string | null;
  createdAt: string;
}

export interface CompanyRequest {
  name: string;
  description: string | null;
  sector: string | null;
  website: string | null;
}
