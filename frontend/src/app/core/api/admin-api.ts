import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { RequestStatus, Role } from '../models/enums';
import { Page } from '../models/page.model';
import { RecruiterRequest } from '../models/recruiter-request.model';
import { AdminStats } from '../models/stats.model';
import { AdminUser } from '../models/user.model';
import { buildParams } from './http-params';

@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/admin`;

  stats(): Observable<AdminStats> {
    return this.http.get<AdminStats>(`${this.base}/stats`);
  }

  users(filter: { role?: Role | ''; q?: string }, page = 0, size = 20): Observable<Page<AdminUser>> {
    return this.http.get<Page<AdminUser>>(`${this.base}/users`, {
      params: buildParams({ role: filter.role, q: filter.q?.trim(), page, size }),
    });
  }

  setEnabled(userId: string, enabled: boolean): Observable<void> {
    return this.http.put<void>(`${this.base}/users/${userId}/enabled`, { enabled });
  }

  changeRole(userId: string, role: Role): Observable<void> {
    return this.http.put<void>(`${this.base}/users/${userId}/role`, { role });
  }

  resetPassword(userId: string): Observable<void> {
    return this.http.post<void>(`${this.base}/users/${userId}/reset-password`, {});
  }

  recruiterRequests(status: RequestStatus | '', page = 0, size = 20): Observable<Page<RecruiterRequest>> {
    return this.http.get<Page<RecruiterRequest>>(`${this.base}/recruiter-requests`, {
      params: buildParams({ status, page, size }),
    });
  }

  approve(requestId: string): Observable<RecruiterRequest> {
    return this.http.post<RecruiterRequest>(`${this.base}/recruiter-requests/${requestId}/approve`, {});
  }

  reject(requestId: string, reason: string): Observable<RecruiterRequest> {
    return this.http.post<RecruiterRequest>(`${this.base}/recruiter-requests/${requestId}/reject`, {
      reason: reason.trim() || null,
    });
  }
}
