import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';

import { routes } from './app.routes';
import { AuthService } from './core/auth/auth-service';
import { CurrentUser } from './core/auth/current-user';
import { authInterceptor } from './core/http/auth-interceptor';
import { errorInterceptor } from './core/http/error-interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'top' })),
    // L'intercepteur d'authentification passe avant celui des erreurs.
    provideHttpClient(withInterceptors([authInterceptor, errorInterceptor])),
    // Détecte la session Keycloak puis synchronise le profil AVANT d'afficher la première page.
    provideAppInitializer(async () => {
      const auth = inject(AuthService);
      const currentUser = inject(CurrentUser);
      await auth.init();
      if (auth.authenticated()) {
        await currentUser.sync();
      }
    }),
  ],
};
