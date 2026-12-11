import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Cv, CvUpdateRequest } from '../models/cv.model';

@Injectable({ providedIn: 'root' })
export class CvApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/cv`;

  /** 201 : CV analysé ; 202 : reçu, analyse en attente (service ML indisponible). Le corps est le même. */
  upload(file: File): Observable<Cv> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<Cv>(this.base, form);
  }

  /** 404 CV_NOT_FOUND tant que le candidat n'a rien téléversé. */
  mine(): Observable<Cv> {
    return this.http.get<Cv>(`${this.base}/me`);
  }

  update(request: CvUpdateRequest): Observable<Cv> {
    return this.http.put<Cv>(`${this.base}/me`, request);
  }

  /** Le candidat déclare avoir relu l'extraction : nécessaire pour postuler. */
  confirm(): Observable<Cv> {
    return this.http.post<Cv>(`${this.base}/me/confirm`, {});
  }
}
