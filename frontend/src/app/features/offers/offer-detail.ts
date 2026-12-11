import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ApplicationApi } from '../../core/api/application-api';
import { OfferApi } from '../../core/api/offer-api';
import { AuthService } from '../../core/auth/auth-service';
import { CurrentUser } from '../../core/auth/current-user';
import { ApiError } from '../../core/models/api-error.model';
import { Offer } from '../../core/models/offer.model';
import { ToastService } from '../../core/notifications/toast-service';
import { Loading } from '../../shared/components/loading';
import { companyHue, initials } from '../../shared/company-hue';
import { LabelPipe } from '../../shared/pipes/label-pipe';

@Component({
  selector: 'app-offer-detail',
  imports: [RouterLink, DatePipe, CurrencyPipe, Loading, LabelPipe],
  templateUrl: './offer-detail.html',
  styleUrl: './offer-detail.scss',
})
export class OfferDetail {
  /** Paramètre de route :id (withComponentInputBinding). */
  readonly id = input.required<string>();

  private readonly offers = inject(OfferApi);
  private readonly applications = inject(ApplicationApi);
  private readonly toasts = inject(ToastService);
  protected readonly auth = inject(AuthService);
  private readonly currentUser = inject(CurrentUser);

  protected readonly offer = signal<Offer | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<ApiError | null>(null);

  protected readonly applying = signal(false);
  protected readonly applied = signal(false);
  /** Erreur de candidature : son code décide du lien d'aide à afficher. */
  protected readonly applyError = signal<ApiError | null>(null);

  protected readonly hue = computed(() => companyHue(this.offer()?.companyName));
  protected readonly initials = computed(() => initials(this.offer()?.companyName));
  protected readonly hasMandatory = computed(() => !!this.offer()?.skills.some((s) => s.mandatory));
  protected readonly hasOptional = computed(() => !!this.offer()?.skills.some((s) => !s.mandatory));

  protected readonly canApply = computed(() => this.auth.role() === 'CANDIDATE' && this.offer()?.status === 'OPEN');
  protected readonly canEdit = computed(
    () => this.auth.role() === 'RECRUITER' && this.currentUser.user()?.companyId === this.offer()?.companyId,
  );

  constructor() {
    effect(() => this.load(this.id()));
  }

  protected apply(): void {
    this.applying.set(true);
    this.applyError.set(null);
    this.applications.apply(this.id()).subscribe({
      next: () => {
        this.applying.set(false);
        this.applied.set(true);
        this.toasts.success('Candidature envoyée.');
      },
      error: (e: ApiError) => {
        this.applying.set(false);
        this.applyError.set(e);
      },
    });
  }

  protected login(): void {
    void this.auth.login(window.location.pathname);
  }

  protected register(): void {
    void this.auth.register();
  }

  private load(id: string): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.applied.set(false);
    this.applyError.set(null);
    this.offers.get(id).subscribe({
      next: (offer) => {
        this.offer.set(offer);
        this.loading.set(false);
      },
      error: (e: ApiError) => {
        this.loadError.set(e);
        this.loading.set(false);
      },
    });
  }
}
