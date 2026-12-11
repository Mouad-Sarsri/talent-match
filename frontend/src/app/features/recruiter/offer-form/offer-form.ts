import { CurrencyPipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { startWith } from 'rxjs';

import { OfferApi } from '../../../core/api/offer-api';
import { ApiError } from '../../../core/models/api-error.model';
import { CONTRACT_TYPES, ContractType } from '../../../core/models/enums';
import { OfferRequest, OfferSkill, SkillSuggestion } from '../../../core/models/offer.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';
import { LabelPipe } from '../../../shared/pipes/label-pipe';

const MAX_SKILLS = 50;

/** Le salaire minimum ne peut pas dépasser le maximum (même règle que le backend). */
function salaryRange(group: AbstractControl): ValidationErrors | null {
  const min = group.get('salaryMin')?.value as number | null;
  const max = group.get('salaryMax')?.value as number | null;
  return min !== null && max !== null && min > max ? { salaryRange: true } : null;
}

/** Création (/recruteur/offres/nouvelle) et modification (/recruteur/offres/:id/modifier) d'une offre. */
@Component({
  selector: 'app-offer-form',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, Loading, LabelPipe, CurrencyPipe],
  templateUrl: './offer-form.html',
  styleUrl: './offer-form.scss',
})
export class OfferForm {
  /** Paramètre de route :id ; absent en création. */
  readonly id = input<string>();

  private readonly fb = inject(FormBuilder);
  private readonly api = inject(OfferApi);
  private readonly toasts = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly contractTypes = CONTRACT_TYPES;
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly suggesting = signal(false);

  protected readonly skills = signal<OfferSkill[]>([]);
  protected readonly suggestions = signal<SkillSuggestion[]>([]);

  protected readonly form = this.fb.group(
    {
      title: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(200)]),
      description: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(20000)]),
      location: this.fb.nonNullable.control('', Validators.maxLength(150)),
      contractType: this.fb.nonNullable.control<ContractType>('CDI', Validators.required),
      salaryMin: this.fb.control<number | null>(null, Validators.min(0)),
      salaryMax: this.fb.control<number | null>(null, Validators.min(0)),
      minYearsExperience: this.fb.control<number | null>(null, [Validators.min(0), Validators.max(60)]),
    },
    { validators: salaryRange },
  );

  /** Valeurs du formulaire en direct, pour l'aperçu de la carte d'offre. */
  private readonly live = toSignal(this.form.valueChanges.pipe(startWith(this.form.getRawValue())), {
    initialValue: this.form.getRawValue(),
  });

  protected readonly preview = computed(() => {
    const v = this.live();
    return {
      title: (v.title ?? '').trim(),
      location: (v.location ?? '').trim(),
      contractType: (v.contractType ?? 'CDI') as ContractType,
      salaryMin: v.salaryMin ?? null,
      salaryMax: v.salaryMax ?? null,
      minYears: v.minYearsExperience ?? null,
      descriptionLength: (v.description ?? '').trim().length,
    };
  });

  constructor() {
    effect(() => {
      const id = this.id();
      if (id) {
        this.loadOffer(id);
      }
    });
  }

  // ------------------------------------------------------------------ compétences

  protected addSkill(input: HTMLInputElement, mandatory: boolean): void {
    const name = input.value.trim();
    input.value = '';
    this.pushSkill(name, mandatory);
  }

  private pushSkill(name: string, mandatory: boolean): void {
    if (!name || this.skills().some((s) => s.name.toLowerCase() === name.toLowerCase())) {
      return;
    }
    if (this.skills().length >= MAX_SKILLS) {
      this.toasts.error(`${MAX_SKILLS} compétences au maximum.`);
      return;
    }
    this.skills.update((list) => [...list, { name, mandatory }]);
  }

  protected toggleMandatory(name: string): void {
    this.skills.update((list) => list.map((s) => (s.name === name ? { ...s, mandatory: !s.mandatory } : s)));
  }

  protected removeSkill(name: string): void {
    this.skills.update((list) => list.filter((s) => s.name !== name));
  }

  /** Propose des compétences détectées dans la description : le recruteur accepte ou ignore, rien n'est ajouté seul. */
  protected suggest(): void {
    const text = this.form.controls.description.value.trim();
    if (!text) {
      this.toasts.info('Rédigez d\'abord la description de l\'offre.');
      return;
    }
    this.suggesting.set(true);
    this.api.suggestSkills(text, this.skills().map((s) => s.name)).subscribe({
      next: (list) => {
        this.suggesting.set(false);
        this.suggestions.set(list);
        if (list.length === 0) {
          this.toasts.info('Aucune compétence supplémentaire détectée.');
        }
      },
      error: (e: ApiError) => {
        this.suggesting.set(false);
        this.toasts.error(e);
      },
    });
  }

  protected acceptSuggestion(suggestion: SkillSuggestion): void {
    this.pushSkill(suggestion.name, false);
    this.suggestions.update((list) => list.filter((s) => s.name !== suggestion.name));
  }

  // ------------------------------------------------------------------ enregistrement

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const request: OfferRequest = {
      title: v.title.trim(),
      description: v.description.trim(),
      location: v.location.trim() || null,
      contractType: v.contractType,
      salaryMin: v.salaryMin,
      salaryMax: v.salaryMax,
      minYearsExperience: v.minYearsExperience,
      skills: this.skills(),
    };
    this.saving.set(true);
    const id = this.id();
    (id ? this.api.update(id, request) : this.api.create(request)).subscribe({
      next: (offer) => {
        this.saving.set(false);
        this.toasts.success(id ? 'Offre mise à jour.' : 'Offre publiée.');
        void this.router.navigate(['/recruteur/offres', offer.id, 'candidatures']);
      },
      error: (e: ApiError) => {
        this.saving.set(false);
        this.toasts.error(e);
      },
    });
  }

  private loadOffer(id: string): void {
    this.loading.set(true);
    this.api.get(id).subscribe({
      next: (o) => {
        this.form.patchValue({
          title: o.title,
          description: o.description,
          location: o.location ?? '',
          contractType: o.contractType,
          salaryMin: o.salaryMin,
          salaryMax: o.salaryMax,
          minYearsExperience: o.minYearsExperience,
        });
        this.skills.set(o.skills);
        this.loading.set(false);
      },
      error: (e: ApiError) => {
        this.loading.set(false);
        this.toasts.error(e);
      },
    });
  }
}
