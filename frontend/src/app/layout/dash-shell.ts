import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../core/auth/auth-service';
import { CurrentUser } from '../core/auth/current-user';
import { LabelPipe } from '../shared/pipes/label-pipe';

interface MenuItem {
  label: string;
  path: string;
  icon: string;
}

/**
 * Cadre commun des espaces connectés (candidat, recruteur, administrateur) : barre latérale avec la
 * personne connectée et le menu de son rôle, contenu de la page à droite.
 */
@Component({
  selector: 'app-dash-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LabelPipe],
  templateUrl: './dash-shell.html',
  styleUrl: './dash-shell.scss',
})
export class DashShell {
  protected readonly auth = inject(AuthService);
  protected readonly currentUser = inject(CurrentUser);

  protected readonly initials = computed(() => {
    const u = this.currentUser.user();
    const letters = `${u?.firstName?.[0] ?? ''}${u?.lastName?.[0] ?? ''}` || (u?.email?.[0] ?? '?');
    return letters.toUpperCase();
  });

  protected readonly items = computed<MenuItem[]>(() => {
    const profile: MenuItem = { label: 'Mon profil', path: '/profil', icon: 'person' };
    switch (this.auth.role()) {
      case 'CANDIDATE':
        return [
          { label: 'Tableau de bord', path: '/candidat/tableau-de-bord', icon: 'speedometer2' },
          { label: 'Mon CV', path: '/candidat/cv', icon: 'file-earmark-person' },
          { label: 'Mes candidatures', path: '/candidat/candidatures', icon: 'send-check' },
          { label: 'Recommandations', path: '/candidat/recommandations', icon: 'stars' },
          { label: 'Devenir recruteur', path: '/candidat/devenir-recruteur', icon: 'briefcase' },
          profile,
        ];
      case 'RECRUITER':
        return [
          { label: 'Tableau de bord', path: '/recruteur/tableau-de-bord', icon: 'speedometer2' },
          { label: 'Mon entreprise', path: '/recruteur/entreprise', icon: 'building' },
          { label: 'Publier une offre', path: '/recruteur/offres/nouvelle', icon: 'send' },
          profile,
        ];
      case 'ADMIN':
        return [
          { label: 'Tableau de bord', path: '/admin/tableau-de-bord', icon: 'speedometer2' },
          { label: 'Utilisateurs', path: '/admin/utilisateurs', icon: 'people' },
          { label: 'Demandes recruteur', path: '/admin/demandes-recruteur', icon: 'person-check' },
          profile,
        ];
      default:
        return [profile];
    }
  });

  protected logout(): void {
    this.currentUser.clear();
    void this.auth.logout();
  }
}
