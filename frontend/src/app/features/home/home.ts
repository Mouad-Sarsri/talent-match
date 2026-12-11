import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { OfferApi } from '../../core/api/offer-api';
import { AuthService } from '../../core/auth/auth-service';
import { CONTRACT_TYPES, ContractType } from '../../core/models/enums';
import { Offer } from '../../core/models/offer.model';
import { Loading } from '../../shared/components/loading';
import { OfferCard } from '../../shared/components/offer-card';
import { companyHue, initials } from '../../shared/company-hue';
import { LabelPipe } from '../../shared/pipes/label-pipe';

/** Nombre d'offres récentes chargées pour calculer les entreprises et compétences affichées. */
const SAMPLE_SIZE = 100;

const CONTRACT_ICONS: Record<ContractType, string> = {
  CDI: 'briefcase',
  CDD: 'calendar-range',
  STAGE: 'mortarboard',
  ALTERNANCE: 'arrow-repeat',
  FREELANCE: 'laptop',
};

interface CompanyTile {
  id: string;
  name: string;
  openOffers: number;
  location: string | null;
}

interface CityTile {
  name: string;
  offers: number;
  companies: number;
  hue: number;
}

const WEEK_MS = 7 * 24 * 60 * 60 * 1000;

/**
 * Page d'accueil. Tous les chiffres viennent de l'API : nombre d'offres, répartition par contrat,
 * entreprises qui recrutent. Rien n'est inventé ; si l'API est indisponible, les sections concernées
 * disparaissent et la recherche reste utilisable.
 */
@Component({
  selector: 'app-home',
  imports: [ReactiveFormsModule, RouterLink, OfferCard, Loading, LabelPipe],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly api = inject(OfferApi);
  protected readonly auth = inject(AuthService);

  protected readonly contractTypes = CONTRACT_TYPES;
  protected readonly contractIcons = CONTRACT_ICONS;

  protected readonly searchForm = this.fb.nonNullable.group({
    keyword: '',
    location: '',
    contractType: '' as ContractType | '',
  });

  protected readonly loading = signal(true);
  protected readonly total = signal(0);
  protected readonly sample = signal<Offer[]>([]);
  protected readonly contractCounts = signal<Partial<Record<ContractType, number>>>({});
  protected readonly activeFilter = signal<ContractType | ''>('');

  /** Offres vedettes : les plus récentes, éventuellement filtrées par contrat. */
  protected readonly featured = computed(() => {
    const filter = this.activeFilter();
    const list = filter ? this.sample().filter((o) => o.contractType === filter) : this.sample();
    return list.slice(0, 6);
  });

  protected readonly companies = computed<CompanyTile[]>(() => {
    const byId = new Map<string, CompanyTile>();
    for (const offer of this.sample()) {
      const tile = byId.get(offer.companyId) ?? {
        id: offer.companyId,
        name: offer.companyName ?? 'Entreprise',
        openOffers: 0,
        location: offer.location,
      };
      tile.openOffers += 1;
      byId.set(offer.companyId, tile);
    }
    return [...byId.values()].sort((a, b) => b.openOffers - a.openOffers).slice(0, 8);
  });

  /** Villes les plus présentes dans les offres chargées (regroupées sans tenir compte de la casse). */
  protected readonly cities = computed<CityTile[]>(() => {
    const byKey = new Map<string, { name: string; offers: number; companies: Set<string> }>();
    for (const offer of this.sample()) {
      const name = offer.location?.trim();
      if (!name) continue;
      const entry = byKey.get(name.toLowerCase()) ?? { name, offers: 0, companies: new Set<string>() };
      entry.offers += 1;
      entry.companies.add(offer.companyId);
      byKey.set(name.toLowerCase(), entry);
    }
    return [...byKey.values()]
      .sort((a, b) => b.offers - a.offers)
      .slice(0, 6)
      .map((c) => ({ name: c.name, offers: c.offers, companies: c.companies.size, hue: companyHue(c.name) }));
  });

  /** Compétences les plus demandées : propositions de recherche rapide. */
  protected readonly popularSkills = computed(() => {
    const counts = new Map<string, { name: string; count: number }>();
    for (const offer of this.sample()) {
      for (const skill of offer.skills) {
        const key = skill.name.toLowerCase();
        const entry = counts.get(key) ?? { name: skill.name, count: 0 };
        entry.count += 1;
        counts.set(key, entry);
      }
    }
    return [...counts.values()].sort((a, b) => b.count - a.count).slice(0, 5).map((s) => s.name);
  });

  /** Offres publiées depuis moins de sept jours, parmi les offres chargées. */
  protected readonly recentCount = computed(() => {
    const limit = Date.now() - WEEK_MS;
    return this.sample().filter((o) => new Date(o.createdAt).getTime() >= limit).length;
  });

  protected readonly companyCount = computed(() => new Set(this.sample().map((o) => o.companyId)).size);

  protected readonly skillCount = computed(
    () => new Set(this.sample().flatMap((o) => o.skills.map((s) => s.name.toLowerCase()))).size,
  );

  /** Espace personnel à proposer selon le rôle. */
  protected readonly dashboardLink = computed(() => {
    switch (this.auth.role()) {
      case 'CANDIDATE':
        return '/candidat/tableau-de-bord';
      case 'RECRUITER':
        return '/recruteur/tableau-de-bord';
      case 'ADMIN':
        return '/admin/tableau-de-bord';
      default:
        return null;
    }
  });

  protected readonly steps = [
    { icon: 'cloud-upload', title: 'Déposez votre CV', text: 'PDF ou Word : nous en extrayons vos compétences, expériences et formations.' },
    { icon: 'pencil-square', title: 'Vérifiez et complétez', text: 'Vous relisez les informations extraites et les corrigez avant de postuler.' },
    { icon: 'graph-up-arrow', title: 'Découvrez vos offres', text: 'Les offres les plus proches de votre profil vous sont recommandées, classées par score.' },
    { icon: 'send-check', title: 'Postulez, suivez', text: 'Chaque candidature reçoit un score expliqué ; vous suivez son statut depuis votre espace.' },
  ];

  protected readonly benefits = [
    { icon: 'cpu', title: 'Matching par IA', text: 'Similarité sémantique entre votre CV et l\'offre, complétée par les compétences et l\'expérience demandées.' },
    { icon: 'patch-check', title: 'Un score expliqué', text: 'Compétences communes, compétences obligatoires manquantes, expérience : vous savez pourquoi.' },
    { icon: 'lightning-charge', title: 'Postuler en un clic', text: 'Votre CV confirmé est réutilisé : une candidature prend quelques secondes.' },
  ];

  constructor() {
    const counts$ = CONTRACT_TYPES.map((type) => this.api.search({ contractType: type }, 0, 1));
    forkJoin([this.api.search({}, 0, SAMPLE_SIZE), ...counts$]).subscribe({
      next: ([latest, ...perType]) => {
        this.total.set(latest.totalElements);
        this.sample.set(latest.items);
        this.contractCounts.set(Object.fromEntries(CONTRACT_TYPES.map((t, i) => [t, perType[i].totalElements])));
        this.loading.set(false);
      },
      // La page d'accueil reste utilisable sans les chiffres : la recherche fonctionne.
      error: () => this.loading.set(false),
    });
  }

  protected search(): void {
    const { keyword, location, contractType } = this.searchForm.getRawValue();
    void this.router.navigate(['/offres'], {
      queryParams: { keyword: keyword.trim() || null, location: location.trim() || null, contractType: contractType || null },
    });
  }

  protected setFilter(type: ContractType | ''): void {
    this.activeFilter.set(type);
  }

  protected readonly initials = initials;
  protected readonly hueOf = companyHue;

  /** Largeurs alternées des tuiles de villes (1/4, 1/4, 1/2 puis 1/2, 1/4, 1/4), comme la maquette. */
  protected readonly cityCols = ['col-lg-3', 'col-lg-3', 'col-lg-6', 'col-lg-6', 'col-lg-3', 'col-lg-3'];

  protected searchSkill(name: string): void {
    void this.router.navigate(['/offres'], { queryParams: { keyword: name } });
  }

  protected register(): void {
    void this.auth.register();
  }

  protected login(): void {
    void this.auth.login('/');
  }
}
