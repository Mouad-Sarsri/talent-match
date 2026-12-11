import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { Role } from '../models/enums';
import { AuthService } from './auth-service';

/** Exige une session ; sinon redirige vers la page de connexion Keycloak puis revient ici. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.authenticated()) {
    return true;
  }
  void auth.login(state.url);
  return false;
};

/** Exige une session ET l'un des rôles donnés (les droits réels restent contrôlés par le backend). */
export const roleGuard =
  (...roles: Role[]): CanActivateFn =>
  (_route, state) => {
    const auth = inject(AuthService);
    if (!auth.authenticated()) {
      void auth.login(state.url);
      return false;
    }
    return auth.hasRole(...roles) || inject(Router).createUrlTree(['/acces-refuse']);
  };
