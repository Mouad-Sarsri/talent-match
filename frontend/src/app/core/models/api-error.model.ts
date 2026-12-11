/** Erreur de l'API (ProblemDetail RFC 9457) normalisée pour l'interface. */
export interface ApiError {
  status: number;
  title: string;
  detail: string;
  /** Code stable renvoyé par le backend (ex. CV_NOT_CONFIRMED) : à préférer au texte pour décider quoi faire. */
  code: string | null;
  /** Erreurs par champ pour VALIDATION_ERROR. */
  fieldErrors: Record<string, string>;
}

export function isApiError(value: unknown): value is ApiError {
  return typeof value === 'object' && value !== null && 'status' in value && 'detail' in value && 'fieldErrors' in value;
}
