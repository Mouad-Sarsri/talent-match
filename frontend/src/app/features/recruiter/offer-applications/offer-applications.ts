import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ApplicationApi } from '../../../core/api/application-api';
import { OfferApi } from '../../../core/api/offer-api';
import { RecruiterApplication } from '../../../core/models/application.model';
import { ApiError } from '../../../core/models/api-error.model';
import { ApplicationStatus, NEXT_APPLICATION_STATUSES } from '../../../core/models/enums';
import { Offer } from '../../../core/models/offer.model';
import { Page } from '../../../core/models/page.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { EmptyState } from '../../../shared/components/empty-state';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { Pagination } from '../../../shared/components/pagination';
import { ScoreBadge } from '../../../shared/components/score-badge';
import { ScoreDetailsView } from '../../../shared/components/score-details';
import { StatusBadge } from '../../../shared/components/status-badge';
import { LabelPipe } from '../../../shared/pipes/label-pipe';

/** Candidatures d'une offre, classées par score décroissant (le backend fait le tri). */
@Component({
  selector: 'app-offer-applications',
  imports: [RouterLink, DatePipe, PageHeader, Loading, EmptyState, Pagination, ScoreBadge, ScoreDetailsView, StatusBadge, LabelPipe],
  templateUrl: './offer-applications.html',
})
export class OfferApplications {
  /** Paramètre de route :id. */
  readonly id = input.required<string>();

  private readonly api = inject(ApplicationApi);
  private readonly offers = inject(OfferApi);
  private readonly toasts = inject(ToastService);

  protected readonly offer = signal<Offer | null>(null);
  protected readonly result = signal<Page<RecruiterApplication> | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly expanded = signal<string | null>(null);
  protected readonly rescoring = signal(false);
  protected readonly busyId = signal<string | null>(null);

  private page = 0;

  constructor() {
    effect(() => {
      const id = this.id();
      this.offers.get(id).subscribe({ next: (o) => this.offer.set(o), error: () => this.offer.set(null) });
      this.page = 0;
      this.load();
    });
  }

  protected nextStatuses(status: ApplicationStatus): readonly ApplicationStatus[] {
    return NEXT_APPLICATION_STATUSES[status];
  }

  protected goToPage(page: number): void {
    this.page = page;
    this.load();
  }

  protected toggle(id: string): void {
    this.expanded.update((current) => (current === id ? null : id));
  }

  protected changeStatus(application: RecruiterApplication, status: ApplicationStatus): void {
    this.busyId.set(application.id);
    this.api.changeStatus(application.id, status).subscribe({
      next: () => {
        this.busyId.set(null);
        this.toasts.success('Statut mis à jour.');
        this.load();
      },
      error: (e: ApiError) => {
        this.busyId.set(null);
        this.toasts.error(e);
      },
    });
  }

  protected rescore(): void {
    this.rescoring.set(true);
    this.api.rescore(this.id()).subscribe({
      next: (r) => {
        this.rescoring.set(false);
        this.toasts.success(`${r.rescored} score(s) recalculé(s)${r.skipped ? `, ${r.skipped} ignoré(s)` : ''}.`);
        this.load();
      },
      error: (e: ApiError) => {
        this.rescoring.set(false);
        this.toasts.error(e);
      },
    });
  }

  private load(): void {
    this.api.forOffer(this.id(), this.page).subscribe({
      next: (page) => {
        this.result.set(page);
        this.error.set(null);
        this.loading.set(false);
      },
      error: (e: ApiError) => {
        this.error.set(e);
        this.loading.set(false);
      },
    });
  }
}
