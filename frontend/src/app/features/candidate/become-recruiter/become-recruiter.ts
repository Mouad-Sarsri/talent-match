import { DatePipe, LowerCasePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { RecruiterRequestApi } from '../../../core/api/recruiter-request-api';
import { AuthService } from '../../../core/auth/auth-service';
import { ApiError } from '../../../core/models/api-error.model';
import { RecruiterRequest } from '../../../core/models/recruiter-request.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { LabelPipe } from '../../../shared/pipes/label-pipe';

/** Un compte recruteur n'est jamais automatique : le candidat fait une demande qu'un administrateur valide. */
@Component({
  selector: 'app-become-recruiter',
  imports: [ReactiveFormsModule, DatePipe, LowerCasePipe, PageHeader, Loading, LabelPipe],
  templateUrl: './become-recruiter.html',
})
export class BecomeRecruiter {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(RecruiterRequestApi);
  private readonly toasts = inject(ToastService);
  protected readonly auth = inject(AuthService);

  protected readonly form = this.fb.nonNullable.group({
    companyName: ['', [Validators.required, Validators.maxLength(120)]],
    jobTitle: ['', [Validators.required, Validators.maxLength(120)]],
    companyWebsite: ['', [Validators.maxLength(255), Validators.pattern(/^$|^https?:\/\/\S+$/)]],
  });

  protected readonly request = signal<RecruiterRequest | null>(null);
  protected readonly loading = signal(true);
  protected readonly submitting = signal(false);

  constructor() {
    this.api.mine().subscribe({
      next: (r) => {
        this.request.set(r);
        this.loading.set(false);
      },
      // 404 : aucune demande pour l'instant, on affiche le formulaire.
      error: () => this.loading.set(false),
    });
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.submitting.set(true);
    this.api.submit({ companyName: v.companyName.trim(), jobTitle: v.jobTitle.trim(), companyWebsite: v.companyWebsite.trim() || null }).subscribe({
      next: (r) => {
        this.submitting.set(false);
        this.request.set(r);
        this.toasts.success('Demande envoyée : un administrateur va l\'examiner.');
      },
      error: (e: ApiError) => {
        this.submitting.set(false);
        this.toasts.error(e);
      },
    });
  }

  protected showForm(): boolean {
    const r = this.request();
    return !r || r.status === 'REJECTED';
  }
}
