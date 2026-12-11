import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AdminApi } from '../../../core/api/admin-api';
import { ApiError } from '../../../core/models/api-error.model';
import { ApplicationStatus, OfferStatus, ROLES, Role } from '../../../core/models/enums';
import { AdminStats } from '../../../core/models/stats.model';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { StatusBadge } from '../../../shared/components/status-badge';
import { LabelPipe } from '../../../shared/pipes/label-pipe';

const STATUS_ORDER: ApplicationStatus[] = ['SUBMITTED', 'VIEWED', 'INTERVIEW', 'ACCEPTED', 'REJECTED'];
const OFFER_STATUSES: OfferStatus[] = ['OPEN', 'CLOSED'];

@Component({
  selector: 'app-admin-dashboard',
  imports: [RouterLink, DecimalPipe, PageHeader, Loading, StatusBadge, LabelPipe],
  templateUrl: './admin-dashboard.html',
})
export class AdminDashboard {
  private readonly api = inject(AdminApi);

  protected readonly stats = signal<AdminStats | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly roles = ROLES;
  protected readonly statuses = STATUS_ORDER;
  protected readonly offerStatuses = OFFER_STATUSES;

  constructor() {
    this.api.stats().subscribe({
      next: (s) => {
        this.stats.set(s);
        this.loading.set(false);
      },
      error: (e: ApiError) => {
        this.error.set(e);
        this.loading.set(false);
      },
    });
  }

  protected users(role: Role): number {
    return this.stats()?.usersByRole[role] ?? 0;
  }

  protected applications(status: ApplicationStatus): number {
    return this.stats()?.applications.byStatus[status] ?? 0;
  }

  protected offers(status: OfferStatus): number {
    return this.stats()?.offersByStatus[status] ?? 0;
  }
}
