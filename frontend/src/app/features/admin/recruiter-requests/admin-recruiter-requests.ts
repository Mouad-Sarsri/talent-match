import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { AdminApi } from '../../../core/api/admin-api';
import { ApiError } from '../../../core/models/api-error.model';
import { REQUEST_STATUSES, RequestStatus } from '../../../core/models/enums';
import { Page } from '../../../core/models/page.model';
import { RecruiterRequest } from '../../../core/models/recruiter-request.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { ConfirmModal } from '../../../shared/components/confirm-modal';
import { EmptyState } from '../../../shared/components/empty-state';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { Pagination } from '../../../shared/components/pagination';
import { LabelPipe } from '../../../shared/pipes/label-pipe';

@Component({
  selector: 'app-admin-recruiter-requests',
  imports: [FormsModule, DatePipe, PageHeader, Loading, EmptyState, Pagination, ConfirmModal, LabelPipe],
  templateUrl: './admin-recruiter-requests.html',
})
export class AdminRecruiterRequests {
  private readonly api = inject(AdminApi);
  private readonly toasts = inject(ToastService);

  protected readonly statuses = REQUEST_STATUSES;
  protected readonly status = signal<RequestStatus | ''>('PENDING');
  protected readonly result = signal<Page<RecruiterRequest> | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly busy = signal(false);

  protected readonly toReject = signal<RecruiterRequest | null>(null);
  protected rejectReason = '';

  private page = 0;

  constructor() {
    this.load();
  }

  protected setStatus(status: RequestStatus | ''): void {
    this.status.set(status);
    this.page = 0;
    this.load();
  }

  protected goToPage(page: number): void {
    this.page = page;
    this.load();
  }

  protected approve(request: RecruiterRequest): void {
    this.busy.set(true);
    this.api.approve(request.id).subscribe({
      next: () => {
        this.busy.set(false);
        this.toasts.success(`Compte recruteur accordé à ${request.email}.`);
        this.load();
      },
      error: (e: ApiError) => {
        this.busy.set(false);
        this.toasts.error(e);
      },
    });
  }

  protected openReject(request: RecruiterRequest): void {
    this.rejectReason = '';
    this.toReject.set(request);
  }

  protected confirmReject(): void {
    const request = this.toReject();
    if (!request) {
      return;
    }
    this.busy.set(true);
    this.api.reject(request.id, this.rejectReason).subscribe({
      next: () => {
        this.busy.set(false);
        this.toReject.set(null);
        this.toasts.success('Demande refusée.');
        this.load();
      },
      error: (e: ApiError) => {
        this.busy.set(false);
        this.toReject.set(null);
        this.toasts.error(e);
      },
    });
  }

  private load(): void {
    this.loading.set(true);
    this.api.recruiterRequests(this.status(), this.page).subscribe({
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
