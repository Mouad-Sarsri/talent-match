import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { OfferApi } from '../../../core/api/offer-api';
import { ApiError } from '../../../core/models/api-error.model';
import { RecommendedOffer } from '../../../core/models/offer.model';
import { EmptyState } from '../../../shared/components/empty-state';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { ScoreBadge } from '../../../shared/components/score-badge';

@Component({
  selector: 'app-recommendations',
  imports: [RouterLink, PageHeader, Loading, EmptyState, ScoreBadge],
  templateUrl: './recommendations.html',
})
export class Recommendations {
  private readonly api = inject(OfferApi);

  protected readonly items = signal<RecommendedOffer[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);

  constructor() {
    this.api.recommended(20).subscribe({
      next: (list) => {
        this.items.set(list);
        this.loading.set(false);
      },
      error: (e: ApiError) => {
        this.error.set(e);
        this.loading.set(false);
      },
    });
  }
}
