import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, EMPTY, forkJoin, map, of, switchMap, tap } from 'rxjs';

import { OfferApi } from '../../core/api/offer-api';
import { ApiError } from '../../core/models/api-error.model';
import { CONTRACT_TYPES, ContractType } from '../../core/models/enums';
import { Offer } from '../../core/models/offer.model';
import { Page } from '../../core/models/page.model';
import { EmptyState } from '../../shared/components/empty-state';
import { Loading } from '../../shared/components/loading';
import { OfferCard } from '../../shared/components/offer-card';
import { Pagination } from '../../shared/components/pagination';
import { LabelPipe } from '../../shared/pipes/label-pipe';

const PAGE_SIZE = 9;

/** Liste publique des offres. Les filtres et la page vivent dans l'URL : lien partageable, bouton retour fonctionnel. */
@Component({
  selector: 'app-offer-list',
  imports: [ReactiveFormsModule, RouterLink, OfferCard, Pagination, Loading, EmptyState, LabelPipe],
  templateUrl: './offer-list.html',
  styleUrl: './offer-list.scss',
})
export class OfferList {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly api = inject(OfferApi);

  protected readonly contractTypes = CONTRACT_TYPES;
  protected readonly form = this.fb.nonNullable.group({
    keyword: '',
    location: '',
    contractType: '' as ContractType | '',
  });

  protected readonly result = signal<Page<Offer> | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<ApiError | null>(null);
  /** Nombre d'offres par type de contrat pour la recherche courante (mot-clé et ville inclus). */
  protected readonly counts = signal<Partial<Record<ContractType, number>>>({});
  protected readonly activeContract = signal<ContractType | ''>('');

  constructor() {
    this.route.queryParamMap
      .pipe(
        tap((params) => {
          this.form.setValue(
            {
              keyword: params.get('keyword') ?? '',
              location: params.get('location') ?? '',
              contractType: (params.get('contractType') as ContractType | null) ?? '',
            },
            { emitEvent: false },
          );
          this.loading.set(true);
          this.error.set(null);
        }),
        switchMap((params) => {
          const keyword = params.get('keyword') ?? '';
          const location = params.get('location') ?? '';
          const contractType = (params.get('contractType') as ContractType | null) ?? '';
          this.activeContract.set(contractType);
          const page$ = this.api.search({ keyword, location, contractType }, Number(params.get('page') ?? 0), PAGE_SIZE).pipe(
            catchError((e: ApiError) => {
              this.error.set(e);
              this.loading.set(false);
              return EMPTY;
            }),
          );
          // Les effectifs par contrat sont un confort : s'ils échouent, la liste s'affiche quand même.
          const counts$ = forkJoin(CONTRACT_TYPES.map((type) => this.api.search({ keyword, location, contractType: type }, 0, 1))).pipe(
            map((pages) => Object.fromEntries(CONTRACT_TYPES.map((t, i) => [t, pages[i].totalElements])) as Partial<Record<ContractType, number>>),
            catchError(() => of({} as Partial<Record<ContractType, number>>)),
          );
          return forkJoin({ page: page$, counts: counts$ });
        }),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe(({ page, counts }) => {
        this.result.set(page);
        this.counts.set(counts);
        this.loading.set(false);
      });
  }

  protected search(): void {
    this.navigate({ ...this.form.getRawValue(), page: null });
  }

  protected reset(): void {
    this.navigate({ keyword: null, location: null, contractType: null, page: null });
  }

  protected pickContract(type: ContractType | ''): void {
    this.navigate({ contractType: type || null, page: null });
  }

  protected goToPage(page: number): void {
    this.navigate({ page: page || null });
  }

  private navigate(params: Record<string, string | number | null>): void {
    const clean = Object.fromEntries(Object.entries(params).map(([k, v]) => [k, v === '' ? null : v]));
    void this.router.navigate([], { queryParams: clean, queryParamsHandling: 'merge' });
  }
}
