import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { CompanyApi } from '../../../core/api/company-api';
import { CurrentUser } from '../../../core/auth/current-user';
import { ApiError } from '../../../core/models/api-error.model';
import { CompanyRequest } from '../../../core/models/company.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';

/** Création (première fois) ou modification de l'entreprise du recruteur. */
@Component({
  selector: 'app-company-page',
  imports: [ReactiveFormsModule, PageHeader, Loading],
  templateUrl: './company-page.html',
})
export class CompanyPage {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(CompanyApi);
  private readonly toasts = inject(ToastService);
  private readonly router = inject(Router);
  private readonly currentUser = inject(CurrentUser);

  protected readonly companyId = signal<string | null>(this.currentUser.user()?.companyId ?? null);
  protected readonly loading = signal(this.companyId() !== null);
  protected readonly saving = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(150)]],
    sector: ['', Validators.maxLength(100)],
    website: ['', [Validators.maxLength(255), Validators.pattern(/^$|^https?:\/\/\S+$/)]],
    description: ['', Validators.maxLength(5000)],
  });

  constructor() {
    const id = this.companyId();
    if (id) {
      this.api.get(id).subscribe({
        next: (c) => {
          this.form.patchValue({
            name: c.name,
            sector: c.sector ?? '',
            website: c.website ?? '',
            description: c.description ?? '',
          });
          this.loading.set(false);
        },
        error: (e: ApiError) => {
          this.loading.set(false);
          this.toasts.error(e);
        },
      });
    }
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const request: CompanyRequest = {
      name: v.name.trim(),
      sector: v.sector.trim() || null,
      website: v.website.trim() || null,
      description: v.description.trim() || null,
    };
    this.saving.set(true);
    const id = this.companyId();
    const call = id ? this.api.update(id, request) : this.api.create(request);
    call.subscribe({
      next: async (company) => {
        this.companyId.set(company.id);
        // Le profil contient companyId : on le recharge pour que le reste de l'interface le voie.
        await this.currentUser.sync();
        this.saving.set(false);
        this.toasts.success(id ? 'Entreprise mise à jour.' : 'Entreprise créée : vous pouvez publier une offre.');
        if (!id) {
          void this.router.navigate(['/recruteur/tableau-de-bord']);
        }
      },
      error: (e: ApiError) => {
        this.saving.set(false);
        this.toasts.error(e);
      },
    });
  }
}
