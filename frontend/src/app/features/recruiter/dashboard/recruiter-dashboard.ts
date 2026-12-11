import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';

import { OfferApi } from '../../../core/api/offer-api';
import { StatsApi } from '../../../core/api/stats-api';
import { CurrentUser } from '../../../core/auth/current-user';
import { ApiError } from '../../../core/models/api-error.model';
import { ApplicationStatus } from '../../../core/models/enums';
import { RecruiterOfferRow, RecruiterStats } from '../../../core/models/stats.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { ConfirmModal } from '../../../shared/components/confirm-modal';
import { EmptyState } from '../../../shared/components/empty-state';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { LabelPipe } from '../../../shared/pipes/label-pipe';
import { StatusBadge } from '../../../shared/components/status-badge';

const STATUS_ORDER: ApplicationStatus[] = ['SUBMITTED', 'VIEWED', 'INTERVIEW', 'ACCEPTED', 'REJECTED'];

@Component({
  selector: 'app-recruiter-dashboard',
  imports: [RouterLink, DatePipe, DecimalPipe, PageHeader, Loading, EmptyState, ConfirmModal, LabelPipe, StatusBadge],
  templateUrl: './recruiter-dashboard.html',
})
export class RecruiterDashboard {
  private readonly statsApi = inject(StatsApi);
  private readonly offerApi = inject(OfferApi);
  private readonly toasts = inject(ToastService);
  protected readonly currentUser = inject(CurrentUser);

  protected readonly loading = signal(true);
  protected readonly stats = signal<RecruiterStats | null>(null);
  protected readonly offers = signal<RecruiterOfferRow[]>([]);
  protected readonly hasCompany = computed(() => !!this.currentUser.user()?.companyId);
  protected readonly statuses = STATUS_ORDER;

  /** Offre dont la clôture attend confirmation. */
  protected readonly toClose = signal<RecruiterOfferRow | null>(null);
  protected readonly closing = signal(false);

  constructor() {
    this.load();
  }

  protected count(status: ApplicationStatus): number {
    return this.stats()?.applicationsByStatus[status] ?? 0;
  }

  protected confirmClose(): void {
    const offer = this.toClose();
    if (!offer) {
      return;
    }
    this.closing.set(true);
    this.offerApi.close(offer.offerId).subscribe({
      next: () => {
        this.closing.set(false);
        this.toClose.set(null);
        this.toasts.success('Offre clôturée.');
        this.load();
      },
      error: (e: ApiError) => {
        this.closing.set(false);
        this.toClose.set(null);
        this.toasts.error(e);
      },
    });
  }

  private load(): void {
    forkJoin({
      stats: this.statsApi.recruiter().pipe(catchError(() => of(null))),
      offers: this.statsApi.recruiterOffers().pipe(catchError(() => of([] as RecruiterOfferRow[]))),
    }).subscribe((r) => {
      this.stats.set(r.stats);
      this.offers.set(r.offers);
      this.loading.set(false);
    });
  }
}
