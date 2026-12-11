import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth-service';
import { CurrentUser } from '../../core/auth/current-user';
import { ApiError } from '../../core/models/api-error.model';
import { ToastService } from '../../core/notifications/toast-service';
import { PageHeader } from '../../shared/components/page-header';
import { LabelPipe } from '../../shared/pipes/label-pipe';

@Component({
  selector: 'app-profile-page',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, LabelPipe],
  templateUrl: './profile-page.html',
})
export class ProfilePage {
  private readonly fb = inject(FormBuilder);
  private readonly toasts = inject(ToastService);
  protected readonly currentUser = inject(CurrentUser);
  protected readonly auth = inject(AuthService);

  protected readonly saving = signal(false);
  protected readonly form = this.fb.nonNullable.group({
    firstName: [this.currentUser.user()?.firstName ?? '', [Validators.required, Validators.maxLength(60)]],
    lastName: [this.currentUser.user()?.lastName ?? '', [Validators.required, Validators.maxLength(60)]],
  });

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.currentUser.updateProfile({ firstName: v.firstName.trim(), lastName: v.lastName.trim() }).subscribe({
      next: () => {
        this.saving.set(false);
        this.toasts.success('Profil mis à jour.');
      },
      error: (e: ApiError) => {
        this.saving.set(false);
        this.toasts.error(e);
      },
    });
  }

  /** Mot de passe et sécurité : gérés par Keycloak, pas par l'application. */
  protected openAccount(): void {
    window.location.href = this.auth.accountUrl();
  }
}
