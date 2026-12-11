import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, of, catchError } from 'rxjs';

import { CvApi } from '../../../core/api/cv-api';
import { OfferApi } from '../../../core/api/offer-api';
import { StatsApi } from '../../../core/api/stats-api';
import { CurrentUser } from '../../../core/auth/current-user';
import { ApplicationStatus } from '../../../core/models/enums';
import { Cv } from '../../../core/models/cv.model';
import { RecommendedOffer } from '../../../core/models/offer.model';
import { CandidateStats } from '../../../core/models/stats.model';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { ScoreBadge } from '../../../shared/components/score-badge';
import { StatusBadge } from '../../../shared/components/status-badge';

const STATUS_ORDER: ApplicationStatus[] = ['SUBMITTED', 'VIEWED', 'INTERVIEW', 'ACCEPTED', 'REJECTED'];

@Component({
  selector: 'app-candidate-dashboard',
  imports: [RouterLink, DecimalPipe, PageHeader, Loading, ScoreBadge, StatusBadge],
  templateUrl: './candidate-dashboard.html',
})
export class CandidateDashboard {
  private readonly statsApi = inject(StatsApi);
  private readonly cvApi = inject(CvApi);
  private readonly offerApi = inject(OfferApi);
  protected readonly currentUser = inject(CurrentUser);

  protected readonly loading = signal(true);
  protected readonly stats = signal<CandidateStats | null>(null);
  protected readonly cv = signal<Cv | null>(null);
  protected readonly recommended = signal<RecommendedOffer[]>([]);
  protected readonly statuses = STATUS_ORDER;

  constructor() {
    // Chaque bloc est indépendant : l'échec d'un appel (ex. pas encore de CV) ne vide pas le tableau de bord.
    forkJoin({
      stats: this.statsApi.candidate().pipe(catchError(() => of(null))),
      cv: this.cvApi.mine().pipe(catchError(() => of(null))),
      recommended: this.offerApi.recommended(3).pipe(catchError(() => of([] as RecommendedOffer[]))),
    }).subscribe((r) => {
      this.stats.set(r.stats);
      this.cv.set(r.cv);
      this.recommended.set(r.recommended);
      this.loading.set(false);
    });
  }

  protected count(status: ApplicationStatus): number {
    return this.stats()?.applicationsByStatus[status] ?? 0;
  }
}
