import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { AuthService } from '../core/auth/auth-service';
import { CurrentUser } from '../core/auth/current-user';
import { LabelPipe } from '../shared/pipes/label-pipe';

interface NavItem {
  label: string;
  path: string;
  icon: string;
}

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive, LabelPipe],
  templateUrl: './navbar.html',
  styleUrl: './navbar.scss',
})
export class Navbar {
  protected readonly auth = inject(AuthService);
  protected readonly currentUser = inject(CurrentUser);

  protected readonly menuOpen = signal(false);
  protected readonly userMenuOpen = signal(false);

  /** Liens propres au rôle de la personne connectée. */
  protected readonly links = computed<NavItem[]>(() => {
    switch (this.auth.role()) {
      case 'CANDIDATE':
        return [{ label: 'Mon espace', path: '/candidat/tableau-de-bord', icon: 'speedometer2' }];
      case 'RECRUITER':
        return [{ label: 'Mon espace', path: '/recruteur/tableau-de-bord', icon: 'speedometer2' }];
      case 'ADMIN':
        return [{ label: 'Administration', path: '/admin/tableau-de-bord', icon: 'speedometer2' }];
      default:
        return [];
    }
  });

  protected toggleMenu(): void {
    this.menuOpen.update((v) => !v);
  }

  protected closeMenus(): void {
    this.menuOpen.set(false);
    this.userMenuOpen.set(false);
  }

  protected toggleUserMenu(): void {
    this.userMenuOpen.update((v) => !v);
  }

  protected login(): void {
    void this.auth.login(window.location.pathname);
  }

  protected register(): void {
    void this.auth.register();
  }

  protected logout(): void {
    this.currentUser.clear();
    void this.auth.logout();
  }
}
