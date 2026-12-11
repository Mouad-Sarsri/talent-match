import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { CandidateStats, RecruiterOfferRow, RecruiterStats } from '../models/stats.model';

@Injectable({ providedIn: 'root' })
export class StatsApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/stats`;

  candidate(): Observable<CandidateStats> {
    return this.http.get<CandidateStats>(`${this.base}/candidate`);
  }

  recruiter(): Observable<RecruiterStats> {
    return this.http.get<RecruiterStats>(`${this.base}/recruiter`);
  }

  recruiterOffers(): Observable<RecruiterOfferRow[]> {
    return this.http.get<RecruiterOfferRow[]>(`${this.base}/recruiter/offers`);
  }
}
