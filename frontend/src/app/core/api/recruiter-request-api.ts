import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { RecruiterRequest, RecruiterRequestPayload } from '../models/recruiter-request.model';

@Injectable({ providedIn: 'root' })
export class RecruiterRequestApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/recruiter-requests`;

  submit(payload: RecruiterRequestPayload): Observable<RecruiterRequest> {
    return this.http.post<RecruiterRequest>(this.base, payload);
  }

  /** 404 tant qu'aucune demande n'a été faite. */
  mine(): Observable<RecruiterRequest> {
    return this.http.get<RecruiterRequest>(`${this.base}/me`);
  }
}
