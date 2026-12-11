import { DatePipe, KeyValuePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { CvApi } from '../../../core/api/cv-api';
import { ApiError } from '../../../core/models/api-error.model';
import { Cv, CvEducation, CvExperience, CvUpdateRequest } from '../../../core/models/cv.model';
import { ToastService } from '../../../core/notifications/toast-service';
import { Loading } from '../../../shared/components/loading';
import { PageHeader } from '../../../shared/components/page-header';

const MAX_FILE_BYTES = 5 * 1024 * 1024;
const ALLOWED_EXTENSIONS = ['.pdf', '.docx'];
const MAX_SKILLS = 100;
const MAX_LANGUAGES = 10;
/** Même format que le backend : AAAA ou AAAA-MM. */
const PARTIAL_DATE = /^(19|20)\d{2}(-(0[1-9]|1[0-2]))?$/;
const POLL_INTERVAL_MS = 8000;

const text = (value: string | null | undefined) => new FormControl(value ?? '', { nonNullable: true });

function experienceGroup(e?: CvExperience) {
  return new FormGroup({
    jobTitle: text(e?.jobTitle),
    companyName: text(e?.companyName),
    startDate: new FormControl(e?.startDate ?? '', { nonNullable: true, validators: [Validators.pattern(PARTIAL_DATE)] }),
    endDate: new FormControl(e?.endDate ?? '', { nonNullable: true, validators: [Validators.pattern(PARTIAL_DATE)] }),
    current: new FormControl(e?.current ?? false, { nonNullable: true }),
    description: new FormControl(e?.description ?? '', { nonNullable: true, validators: [Validators.maxLength(4000)] }),
  });
}

function educationGroup(e?: CvEducation) {
  const year = () => [Validators.min(1950), Validators.max(2100)];
  return new FormGroup({
    degree: text(e?.degree),
    institution: text(e?.institution),
    startYear: new FormControl<number | null>(e?.startYear ?? null, year()),
    endYear: new FormControl<number | null>(e?.endYear ?? null, year()),
  });
}

interface SkillChip {
  name: string;
  category: string | null;
}

/**
 * Parcours du candidat : téléverser son CV, relire ce qui a été extrait, le corriger, puis le valider.
 * La validation est obligatoire pour postuler (le backend renvoie 409 CV_NOT_CONFIRMED sinon).
 */
@Component({
  selector: 'app-cv-page',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, KeyValuePipe, PageHeader, Loading],
  templateUrl: './cv-page.html',
  styleUrl: './cv-page.scss',
})
export class CvPage implements OnInit {
  private readonly api = inject(CvApi);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly cv = signal<Cv | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<ApiError | null>(null);
  protected readonly uploading = signal(false);
  protected readonly uploadError = signal<string | null>(null);
  protected readonly dragging = signal(false);
  protected readonly saving = signal(false);
  protected readonly serverFieldErrors = signal<Record<string, string>>({});

  protected readonly skills = signal<SkillChip[]>([]);
  protected readonly languages = signal<string[]>([]);

  protected readonly experiences = new FormArray<ReturnType<typeof experienceGroup>>([]);
  protected readonly educations = new FormArray<ReturnType<typeof educationGroup>>([]);
  protected readonly form = new FormGroup({
    fullName: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(150)] }),
    email: new FormControl('', { nonNullable: true, validators: [Validators.email, Validators.maxLength(255)] }),
    phone: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(30)] }),
    linkedinUrl: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(255)] }),
    githubUrl: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(255)] }),
    educationLevel: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(50)] }),
    yearsExperience: new FormControl<number | null>(null, [Validators.min(0), Validators.max(60)]),
    experiences: this.experiences,
    educations: this.educations,
  });

  private pollTimer: ReturnType<typeof setInterval> | null = null;

  constructor() {
    this.destroyRef.onDestroy(() => this.stopPolling());
  }

  ngOnInit(): void {
    this.load();
  }

  // ------------------------------------------------------------------ chargement

  protected load(): void {
    this.api.mine().subscribe({
      next: (cv) => this.show(cv),
      error: (e: ApiError) => {
        this.loading.set(false);
        if (e.code === 'CV_NOT_FOUND' || e.status === 404) {
          this.cv.set(null);
        } else {
          this.loadError.set(e);
        }
      },
    });
  }

  private show(cv: Cv): void {
    this.cv.set(cv);
    this.loading.set(false);
    this.loadError.set(null);
    if (cv.status === 'PENDING') {
      this.startPolling();
    } else {
      this.stopPolling();
    }
    if (cv.status === 'DONE') {
      this.fillForm(cv);
    }
  }

  private fillForm(cv: Cv): void {
    this.form.patchValue({
      fullName: cv.fullName ?? '',
      email: cv.email ?? '',
      phone: cv.phone ?? '',
      linkedinUrl: cv.linkedinUrl ?? '',
      githubUrl: cv.githubUrl ?? '',
      educationLevel: cv.educationLevel ?? '',
      yearsExperience: cv.yearsExperience,
    });
    this.skills.set(cv.skills.map((s) => ({ name: s.name, category: s.category })));
    this.languages.set([...cv.languages]);
    this.experiences.clear();
    cv.experiences.forEach((e) => this.experiences.push(experienceGroup(e)));
    this.educations.clear();
    cv.educations.forEach((e) => this.educations.push(educationGroup(e)));
    this.form.markAsPristine();
  }

  /** Tant que le service d'analyse n'a pas répondu, on interroge régulièrement le backend. */
  private startPolling(): void {
    if (this.pollTimer === null) {
      this.pollTimer = setInterval(() => this.load(), POLL_INTERVAL_MS);
    }
  }

  private stopPolling(): void {
    if (this.pollTimer !== null) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }

  // ------------------------------------------------------------------ téléversement

  protected onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = ''; // permet de re-choisir le même fichier
    if (file) {
      this.upload(file);
    }
  }

  protected onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(true);
  }

  protected onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(false);
    const file = event.dataTransfer?.files?.[0];
    if (file) {
      this.upload(file);
    }
  }

  private upload(file: File): void {
    const invalid = this.validateFile(file);
    if (invalid) {
      this.uploadError.set(invalid);
      return;
    }
    this.uploadError.set(null);
    this.uploading.set(true);
    this.api.upload(file).subscribe({
      next: (cv) => {
        this.uploading.set(false);
        this.show(cv);
        this.toasts.success(
          cv.status === 'DONE'
            ? 'CV analysé. Vérifiez les informations ci-dessous.'
            : 'CV reçu. L\'analyse est en attente, elle reprendra automatiquement.',
        );
      },
      error: (e: ApiError) => {
        this.uploading.set(false);
        this.uploadError.set(e.detail);
      },
    });
  }

  private validateFile(file: File): string | null {
    const name = file.name.toLowerCase();
    if (!ALLOWED_EXTENSIONS.some((ext) => name.endsWith(ext))) {
      return 'Format non supporté : envoyez un PDF ou un document Word (.docx).';
    }
    if (file.size === 0) {
      return 'Ce fichier est vide.';
    }
    if (file.size > MAX_FILE_BYTES) {
      return 'Fichier trop volumineux (5 Mo maximum).';
    }
    return null;
  }

  // ------------------------------------------------------------------ édition

  protected addSkill(input: HTMLInputElement): void {
    const name = input.value.trim();
    input.value = '';
    if (!name) {
      return;
    }
    if (this.skills().some((s) => s.name.toLowerCase() === name.toLowerCase())) {
      return;
    }
    if (this.skills().length >= MAX_SKILLS) {
      this.toasts.error(`${MAX_SKILLS} compétences au maximum.`);
      return;
    }
    this.skills.update((list) => [...list, { name, category: null }]);
    this.form.markAsDirty();
  }

  protected removeSkill(name: string): void {
    this.skills.update((list) => list.filter((s) => s.name !== name));
    this.form.markAsDirty();
  }

  protected addLanguage(input: HTMLInputElement): void {
    const name = input.value.trim();
    input.value = '';
    if (!name || this.languages().some((l) => l.toLowerCase() === name.toLowerCase())) {
      return;
    }
    if (this.languages().length >= MAX_LANGUAGES) {
      this.toasts.error(`${MAX_LANGUAGES} langues au maximum.`);
      return;
    }
    this.languages.update((list) => [...list, name]);
    this.form.markAsDirty();
  }

  protected removeLanguage(name: string): void {
    this.languages.update((list) => list.filter((l) => l !== name));
    this.form.markAsDirty();
  }

  protected addExperience(): void {
    this.experiences.push(experienceGroup());
    this.form.markAsDirty();
  }

  protected removeExperience(index: number): void {
    this.experiences.removeAt(index);
    this.form.markAsDirty();
  }

  protected addEducation(): void {
    this.educations.push(educationGroup());
    this.form.markAsDirty();
  }

  protected removeEducation(index: number): void {
    this.educations.removeAt(index);
    this.form.markAsDirty();
  }

  // ------------------------------------------------------------------ enregistrement

  /** Enregistre les corrections ; avec `validate`, déclare ensuite le CV vérifié (condition pour postuler). */
  protected save(validate: boolean): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.toasts.error('Certains champs sont invalides : corrigez-les avant d\'enregistrer.');
      return;
    }
    this.saving.set(true);
    this.serverFieldErrors.set({});
    this.api.update(this.buildRequest()).subscribe({
      next: (cv) => {
        if (!validate) {
          this.saving.set(false);
          this.show(cv);
          this.toasts.success('Modifications enregistrées.');
          return;
        }
        this.api.confirm().subscribe({
          next: (confirmed) => {
            this.saving.set(false);
            this.show(confirmed);
            this.toasts.success('CV validé : vous pouvez postuler.');
          },
          error: (e: ApiError) => this.failSave(e),
        });
      },
      error: (e: ApiError) => this.failSave(e),
    });
  }

  /** Valide sans modifier (le candidat a relu et tout est correct). */
  protected confirmOnly(): void {
    this.saving.set(true);
    this.api.confirm().subscribe({
      next: (cv) => {
        this.saving.set(false);
        this.show(cv);
        this.toasts.success('CV validé : vous pouvez postuler.');
      },
      error: (e: ApiError) => this.failSave(e),
    });
  }

  private failSave(error: ApiError): void {
    this.saving.set(false);
    this.serverFieldErrors.set(error.fieldErrors);
    this.toasts.error(error);
  }

  private buildRequest(): CvUpdateRequest {
    const v = this.form.getRawValue();
    const orNull = (s: string): string | null => s.trim() || null;
    return {
      fullName: orNull(v.fullName),
      email: orNull(v.email),
      phone: orNull(v.phone),
      linkedinUrl: orNull(v.linkedinUrl),
      githubUrl: orNull(v.githubUrl),
      educationLevel: orNull(v.educationLevel),
      yearsExperience: v.yearsExperience,
      languages: this.languages(),
      skills: this.skills().map((s) => ({ name: s.name, category: s.category })),
      experiences: v.experiences
        // Une ligne entièrement vide est ignorée plutôt qu'envoyée au backend.
        .filter((e) => e.jobTitle.trim() || e.companyName.trim())
        .map((e) => ({
          jobTitle: orNull(e.jobTitle),
          companyName: orNull(e.companyName),
          startDate: orNull(e.startDate),
          endDate: e.current ? null : orNull(e.endDate),
          current: e.current,
          description: orNull(e.description),
        })),
      educations: v.educations
        .filter((e) => e.degree.trim() || e.institution.trim())
        .map((e) => ({
          degree: orNull(e.degree),
          institution: orNull(e.institution),
          startYear: e.startYear,
          endYear: e.endYear,
        })),
    };
  }

  protected invalid(control: { invalid: boolean; touched: boolean }): boolean {
    return control.invalid && control.touched;
  }
}
