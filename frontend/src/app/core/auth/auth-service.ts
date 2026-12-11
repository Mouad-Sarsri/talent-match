import { Injectable, computed, signal } from '@angular/core';
import Keycloak from 'keycloak-js';

import { environment } from '../../../environments/environment';
import { Role } from '../models/enums';

/** Enveloppe de keycloak-js : le reste de l'application ne connaît pas la bibliothèque. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak({
    url: environment.keycloak.url,
    realm: environment.keycloak.realm,
    clientId: environment.keycloak.clientId,
  });

  private readonly authenticatedState = signal(false);
  private readonly rolesState = signal<readonly Role[]>([]);

  readonly authenticated = this.authenticatedState.asReadonly();
  readonly roles = this.rolesState.asReadonly();
  /** Rôle principal : un compte n'a qu'un seul rôle métier (le plus élevé l'emporte au cas où). */
  readonly role = computed<Role | null>(() => {
    const roles = this.rolesState();
    return (['ADMIN', 'RECRUITER', 'CANDIDATE'] as const).find((r) => roles.includes(r)) ?? null;
  });

  /** À appeler une seule fois au démarrage : détecte une session Keycloak existante sans forcer la connexion. */
  async init(): Promise<void> {
    try {
      const authenticated = await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
        checkLoginIframe: false,
        // Keycloak injoignable : on affiche quand même les pages publiques au bout de 4 s au lieu d'attendre 10 s.
        messageReceiveTimeout: 4000,
      });
      this.readTokenState(authenticated);
    } catch (error) {
      console.error('Initialisation Keycloak impossible', error);
      this.readTokenState(false);
    }
  }

  login(redirectPath = '/'): Promise<void> {
    return this.keycloak.login({ redirectUri: window.location.origin + redirectPath });
  }

  register(): Promise<void> {
    return this.keycloak.register({ redirectUri: window.location.origin + '/' });
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: window.location.origin });
  }

  hasRole(...roles: Role[]): boolean {
    return roles.some((r) => this.rolesState().includes(r));
  }

  /** Token valide pour l'API (rafraîchi s'il expire dans moins de 30 s), ou null sans session. */
  async accessToken(): Promise<string | null> {
    if (!this.keycloak.authenticated) {
      return null;
    }
    try {
      await this.keycloak.updateToken(30);
    } catch {
      await this.login(window.location.pathname);
      return null;
    }
    return this.keycloak.token ?? null;
  }

  /** Après /auth/sync : le rôle vient d'être attribué, il faut un nouveau token pour qu'il y figure. */
  async forceRefresh(): Promise<void> {
    await this.keycloak.updateToken(-1);
    this.readTokenState(true);
  }

  accountUrl(): string {
    return this.keycloak.createAccountUrl();
  }

  private readTokenState(authenticated: boolean): void {
    this.authenticatedState.set(authenticated);
    const roles = (this.keycloak.tokenParsed?.realm_access?.roles ?? []) as Role[];
    this.rolesState.set(roles);
  }
}
