import { HttpParams } from '@angular/common/http';

/** Construit des paramètres de requête en ignorant les valeurs vides (le backend traite « absent » ≠ « vide »). */
export function buildParams(values: Record<string, string | number | null | undefined>): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== null && value !== undefined && value !== '') {
      params = params.set(key, String(value));
    }
  }
  return params;
}
