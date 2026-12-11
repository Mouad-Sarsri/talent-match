import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map, Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Application, RecruiterApplication, RescoreResponse } from '../models/application.model';
import { ApplicationStatus } from '../models/enums';
import { Page } from '../models/page.model';
import { buildParams } from './http-params';
import { toApplication, toRecruiterApplication } from './score-mapper';

@Injectable({ providedIn: 'root' })
export class ApplicationApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  apply(offerId: string): Observable<Application> {
    return this.http.post<unknown>(`${this.base}/applications`, { offerId }).pipe(map(toApplication));
  }

  mine(): Observable<Application[]> {
    return this.http.get<unknown[]>(`${this.base}/applications/me`).pipe(map((list) => list.map(toApplication)));
  }

  forOffer(offerId: string, page = 0, size = 20): Observable<Page<RecruiterApplication>> {
    return this.http
      .get<Page<unknown>>(`${this.base}/offers/${offerId}/applications`, { params: buildParams({ page, size }) })
      .pipe(map((p) => ({ ...p, items: p.items.map(toRecruiterApplication) })));
  }

  rescore(offerId: string): Observable<RescoreResponse> {
    return this.http.post<RescoreResponse>(`${this.base}/offers/${offerId}/applications/rescore`, {});
  }

  changeStatus(applicationId: string, status: ApplicationStatus): Observable<Application> {
    return this.http
      .patch<unknown>(`${this.base}/applications/${applicationId}/status`, { status })
      .pipe(map(toApplication));
  }
}
