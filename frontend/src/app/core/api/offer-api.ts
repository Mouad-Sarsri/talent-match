import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Offer, OfferFilter, OfferRequest, RecommendedOffer, SkillSuggestion } from '../models/offer.model';
import { Page } from '../models/page.model';
import { buildParams } from './http-params';

@Injectable({ providedIn: 'root' })
export class OfferApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/offers`;

  search(filter: OfferFilter, page = 0, size = 10): Observable<Page<Offer>> {
    const params = buildParams({
      keyword: filter.keyword?.trim(),
      location: filter.location?.trim(),
      contractType: filter.contractType,
      page,
      size,
    });
    return this.http.get<Page<Offer>>(this.base, { params });
  }

  get(id: string): Observable<Offer> {
    return this.http.get<Offer>(`${this.base}/${id}`);
  }

  create(request: OfferRequest): Observable<Offer> {
    return this.http.post<Offer>(this.base, request);
  }

  update(id: string, request: OfferRequest): Observable<Offer> {
    return this.http.put<Offer>(`${this.base}/${id}`, request);
  }

  /** DELETE clôture l'offre (elle reste consultable par ses candidats). */
  close(id: string): Observable<Offer> {
    return this.http.delete<Offer>(`${this.base}/${id}`);
  }

  suggestSkills(text: string, exclude: string[]): Observable<SkillSuggestion[]> {
    return this.http.post<SkillSuggestion[]>(`${this.base}/suggest-skills`, { text, exclude });
  }

  recommended(limit = 10): Observable<RecommendedOffer[]> {
    return this.http.get<RecommendedOffer[]>(`${this.base}/recommended`, { params: buildParams({ limit }) });
  }
}
