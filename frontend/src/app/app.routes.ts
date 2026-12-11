import { Routes } from '@angular/router';

import { authGuard, roleGuard } from './core/auth/auth-guard';

/** Toutes les pages sont chargées à la demande (lazy loading) : le bundle initial reste léger. */
export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'TalentMatch : trouvez l\'offre qui vous correspond',
    loadComponent: () => import('./features/home/home').then((m) => m.Home),
  },

  // ---- Public
  {
    path: 'offres',
    title: 'Offres d\'emploi',
    loadComponent: () => import('./features/offers/offer-list').then((m) => m.OfferList),
  },
  {
    path: 'offres/:id',
    title: 'Détail de l\'offre',
    loadComponent: () => import('./features/offers/offer-detail').then((m) => m.OfferDetail),
  },

  // ---- Candidat
  {
    path: 'candidat',
    loadComponent: () => import('./layout/dash-shell').then((m) => m.DashShell),
    canActivate: [roleGuard('CANDIDATE')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      {
        path: 'tableau-de-bord',
        title: 'Mon espace candidat',
        loadComponent: () => import('./features/candidate/dashboard/candidate-dashboard').then((m) => m.CandidateDashboard),
      },
      {
        path: 'cv',
        title: 'Mon CV',
        loadComponent: () => import('./features/candidate/cv/cv-page').then((m) => m.CvPage),
      },
      {
        path: 'candidatures',
        title: 'Mes candidatures',
        loadComponent: () => import('./features/candidate/applications/my-applications').then((m) => m.MyApplications),
      },
      {
        path: 'recommandations',
        title: 'Offres recommandées',
        loadComponent: () => import('./features/candidate/recommendations/recommendations').then((m) => m.Recommendations),
      },
      {
        path: 'devenir-recruteur',
        title: 'Devenir recruteur',
        loadComponent: () => import('./features/candidate/become-recruiter/become-recruiter').then((m) => m.BecomeRecruiter),
      },
    ],
  },

  // ---- Recruteur
  {
    path: 'recruteur',
    loadComponent: () => import('./layout/dash-shell').then((m) => m.DashShell),
    canActivate: [roleGuard('RECRUITER')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      {
        path: 'tableau-de-bord',
        title: 'Espace recruteur',
        loadComponent: () => import('./features/recruiter/dashboard/recruiter-dashboard').then((m) => m.RecruiterDashboard),
      },
      {
        path: 'entreprise',
        title: 'Mon entreprise',
        loadComponent: () => import('./features/recruiter/company/company-page').then((m) => m.CompanyPage),
      },
      {
        path: 'offres/nouvelle',
        title: 'Publier une offre',
        loadComponent: () => import('./features/recruiter/offer-form/offer-form').then((m) => m.OfferForm),
      },
      {
        path: 'offres/:id/modifier',
        title: 'Modifier l\'offre',
        loadComponent: () => import('./features/recruiter/offer-form/offer-form').then((m) => m.OfferForm),
      },
      {
        path: 'offres/:id/candidatures',
        title: 'Candidatures reçues',
        loadComponent: () =>
          import('./features/recruiter/offer-applications/offer-applications').then((m) => m.OfferApplications),
      },
    ],
  },

  // ---- Administrateur
  {
    path: 'admin',
    loadComponent: () => import('./layout/dash-shell').then((m) => m.DashShell),
    canActivate: [roleGuard('ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      {
        path: 'tableau-de-bord',
        title: 'Administration',
        loadComponent: () => import('./features/admin/dashboard/admin-dashboard').then((m) => m.AdminDashboard),
      },
      {
        path: 'utilisateurs',
        title: 'Utilisateurs',
        loadComponent: () => import('./features/admin/users/admin-users').then((m) => m.AdminUsers),
      },
      {
        path: 'demandes-recruteur',
        title: 'Demandes recruteur',
        loadComponent: () =>
          import('./features/admin/recruiter-requests/admin-recruiter-requests').then((m) => m.AdminRecruiterRequests),
      },
    ],
  },

  // ---- Tout compte connecté
  {
    path: 'profil',
    canActivate: [authGuard],
    title: 'Mon profil',
    loadComponent: () => import('./features/profile/profile-page').then((m) => m.ProfilePage),
  },

  { path: 'acces-refuse', title: 'Accès refusé', loadComponent: () => import('./features/errors/forbidden').then((m) => m.Forbidden) },
  { path: '**', title: 'Page introuvable', loadComponent: () => import('./features/errors/not-found').then((m) => m.NotFound) },
];
