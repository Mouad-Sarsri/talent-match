import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom, Observable, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { SyncResponse, UpdateProfileRequest, User } from '../models/user.model';
import { AuthService } from './auth-service';

/** Profil applicatif de la personne connectée (table users du backend). */
@Injectable({ providedIn: 'root' })
export class CurrentUser {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly base = `${environment.apiBaseUrl}/auth`;

  private readonly userState = signal<User | null>(null);
  readonly user = this.userState.asReadonly();
  readonly displayName = computed(() => {
    const u = this.userState();
    const name = [u?.firstName, u?.lastName].filter(Boolean).join(' ');
    return name || u?.email || '';
  });

  /**
   * Crée ou retrouve le profil côté backend juste après la connexion. À la toute première connexion le
   * rôle vient d'être attribué dans Keycloak : on rafraîchit le token pour qu'il le contienne.
   */
  async sync(): Promise<void> {
    try {
      const response = await firstValueFrom(this.http.post<SyncResponse>(`${this.base}/sync`, {}));
      this.userState.set(response.user);
      if (response.tokenRefreshRequired) {
        await this.auth.forceRefresh();
      }
    } catch (error) {
      console.error('Synchronisation du profil impossible', error);
      this.userState.set(null);
    }
  }

  updateProfile(request: UpdateProfileRequest): Observable<User> {
    return this.http.put<User>(`${this.base}/me`, request).pipe(tap((u) => this.userState.set(u)));
  }

  clear(): void {
    this.userState.set(null);
  }
}
