import { Injectable, signal } from '@angular/core';

import { ApiError } from '../models/api-error.model';

export type ToastKind = 'success' | 'danger' | 'info';

export interface Toast {
  id: number;
  kind: ToastKind;
  message: string;
}

/** Messages éphémères (confirmations et erreurs d'action), affichés par ToastContainer. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  private readonly toastsState = signal<Toast[]>([]);
  readonly toasts = this.toastsState.asReadonly();

  success(message: string): void {
    this.push('success', message);
  }

  info(message: string): void {
    this.push('info', message);
  }

  error(error: ApiError | string): void {
    this.push('danger', typeof error === 'string' ? error : error.detail);
  }

  dismiss(id: number): void {
    this.toastsState.update((list) => list.filter((t) => t.id !== id));
  }

  private push(kind: ToastKind, message: string): void {
    const id = this.nextId++;
    this.toastsState.update((list) => [...list, { id, kind, message }]);
    setTimeout(() => this.dismiss(id), 6000);
  }
}
