import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';

import { ApiError } from '../models/api-error.model';

/** Transforme toute erreur HTTP en ApiError : les composants n'ont jamais à lire un HttpErrorResponse. */
export const errorInterceptor: HttpInterceptorFn = (request, next) =>
  next(request).pipe(catchError((error: unknown) => throwError(() => toApiError(error))));

export function toApiError(error: unknown): ApiError {
  if (!(error instanceof HttpErrorResponse)) {
    return { status: 0, title: 'Erreur', detail: 'Une erreur inattendue est survenue.', code: null, fieldErrors: {} };
  }
  if (error.status === 0) {
    return {
      status: 0,
      title: 'Serveur injoignable',
      detail: 'Impossible de joindre le serveur. Vérifiez votre connexion puis réessayez.',
      code: null,
      fieldErrors: {},
    };
  }
  const body = (error.error ?? {}) as Record<string, unknown>;
  return {
    status: error.status,
    title: typeof body['title'] === 'string' ? body['title'] : 'Erreur',
    detail: typeof body['detail'] === 'string' ? body['detail'] : 'Une erreur est survenue.',
    code: typeof body['code'] === 'string' ? body['code'] : null,
    fieldErrors: (typeof body['errors'] === 'object' && body['errors'] !== null ? body['errors'] : {}) as Record<
      string,
      string
    >,
  };
}
