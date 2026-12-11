import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ApplicationApi } from '../../../core/api/application-api';
import { Application } from '../../../core/models/application.model';
import { ApiError } from '../../../core/models/api-error.model';
import { EmptyState } from '../../../shared/components/empty-state';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { ScoreBadge } from '../../../shared/components/score-badge';
import { ScoreDetailsView } from '../../../shared/components/score-details';
import { StatusBadge } from '../../../shared/components/status-badge';

@Component({
  selector: 'app-my-applications',
  imports: [RouterLink, DatePipe, PageHeader, Loading, EmptyState, ScoreBadge, ScoreDetailsView, StatusBadge],
  templateUrl: './my-applications.html',
})
export class MyApplications {
  private readonly api = inject(ApplicationApi);

  protected readonly items = signal<Application[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);
  /** Identifiant de la candidature dont le détail de score est déplié. */
  protected readonly expanded = signal<string | null>(null);

  constructor() {
    this.api.mine().subscribe({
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

  protected toggle(id: string): void {
    this.expanded.update((current) => (current === id ? null : id));
  }
}
