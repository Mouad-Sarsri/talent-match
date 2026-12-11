import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';

import { AdminApi } from '../../../core/api/admin-api';
import { CurrentUser } from '../../../core/auth/current-user';
import { ApiError } from '../../../core/models/api-error.model';
import { ROLES, Role } from '../../../core/models/enums';
import { Page } from '../../../core/models/page.model';
import { AdminUser } from '../../../core/models/user.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { ConfirmModal } from '../../../shared/components/confirm-modal';
import { EmptyState } from '../../../shared/components/empty-state';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { Pagination } from '../../../shared/components/pagination';
import { LabelPipe } from '../../../shared/pipes/label-pipe';

type PendingAction =
  | { kind: 'toggle'; user: AdminUser }
  | { kind: 'role'; user: AdminUser; role: Role }
  | { kind: 'reset'; user: AdminUser };

@Component({
  selector: 'app-admin-users',
  imports: [ReactiveFormsModule, DatePipe, PageHeader, Loading, EmptyState, Pagination, ConfirmModal, LabelPipe],
  templateUrl: './admin-users.html',
})
export class AdminUsers {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(AdminApi);
  private readonly toasts = inject(ToastService);
  protected readonly me = inject(CurrentUser);

  protected readonly roles = ROLES;
  protected readonly filters = this.fb.nonNullable.group({ q: '', role: '' as Role | '' });
  protected readonly result = signal<Page<AdminUser> | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly pending = signal<PendingAction | null>(null);
  protected readonly busy = signal(false);

  private page = 0;

  constructor() {
    this.load();
  }

  protected search(): void {
    this.page = 0;
    this.load();
  }

  protected goToPage(page: number): void {
    this.page = page;
    this.load();
  }

  protected isMe(user: AdminUser): boolean {
    return user.id === this.me.user()?.id;
  }

  protected askRole(user: AdminUser, select: HTMLSelectElement): void {
    const role = select.value as Role;
    select.value = user.role; // la valeur affichée ne change qu'après confirmation et rechargement
    if (role !== user.role) {
      this.pending.set({ kind: 'role', user, role });
    }
  }

  protected title(): string {
    const p = this.pending();
    if (!p) {
      return '';
    }
    switch (p.kind) {
      case 'toggle':
        return p.user.enabled ? 'Désactiver ce compte ?' : 'Réactiver ce compte ?';
      case 'role':
        return 'Changer le rôle ?';
      case 'reset':
        return 'Envoyer un lien de réinitialisation ?';
    }
  }

  protected message(): string {
    const p = this.pending();
    if (!p) {
      return '';
    }
    switch (p.kind) {
      case 'toggle':
        return p.user.enabled
          ? `${p.user.email} ne pourra plus se connecter.`
          : `${p.user.email} pourra de nouveau se connecter.`;
      case 'role':
        return `${p.user.email} deviendra « ${this.roleLabel(p.role)} » (son rôle actuel est retiré).`;
      case 'reset':
        return `Un e-mail de réinitialisation du mot de passe sera envoyé à ${p.user.email}.`;
    }
  }

  protected confirm(): void {
    const p = this.pending();
    if (!p) {
      return;
    }
    const call =
      p.kind === 'toggle'
        ? this.api.setEnabled(p.user.id, !p.user.enabled)
        : p.kind === 'role'
          ? this.api.changeRole(p.user.id, p.role)
          : this.api.resetPassword(p.user.id);
    this.busy.set(true);
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.pending.set(null);
        this.toasts.success('Action effectuée.');
        this.load();
      },
      error: (e: ApiError) => {
        this.busy.set(false);
        this.pending.set(null);
        this.toasts.error(e);
      },
    });
  }

  private roleLabel(role: Role): string {
    return { CANDIDATE: 'Candidat', RECRUITER: 'Recruteur', ADMIN: 'Administrateur' }[role];
  }

  private load(): void {
    const { q, role } = this.filters.getRawValue();
    this.loading.set(true);
    this.api.users({ q, role }, this.page).subscribe({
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
