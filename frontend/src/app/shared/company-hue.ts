/** Initiales (deux lettres au plus) d'un nom d'entreprise. */
export function initials(name: string | null | undefined): string {
  return (name ?? '?')
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((w) => w[0].toUpperCase())
    .join('');
}

/** Teinte (0–359) stable pour un nom : la même entreprise garde la même couleur d'avatar. */
export function companyHue(name: string | null | undefined): number {
  let hash = 0;
  for (const char of name ?? '') {
    hash = (hash * 31 + char.charCodeAt(0)) % 360;
  }
  return hash;
}
