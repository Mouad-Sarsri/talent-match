import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Company, CompanyRequest } from '../models/company.model';
import { Page } from '../models/page.model';
import { buildParams } from './http-params';

@Injectable({ providedIn: 'root' })
export class CompanyApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/companies`;

  list(filter: { name?: string; sector?: string } = {}, page = 0, size = 20): Observable<Page<Company>> {
    return this.http.get<Page<Company>>(this.base, {
      params: buildParams({ name: filter.name, sector: filter.sector, page, size }),
    });
  }

  get(id: string): Observable<Company> {
    return this.http.get<Company>(`${this.base}/${id}`);
  }

  create(request: CompanyRequest): Observable<Company> {
    return this.http.post<Company>(this.base, request);
  }

  update(id: string, request: CompanyRequest): Observable<Company> {
    return this.http.put<Company>(`${this.base}/${id}`, request);
  }
}
