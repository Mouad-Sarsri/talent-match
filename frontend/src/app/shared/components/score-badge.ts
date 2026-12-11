import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';

/** Score de matching sur 100, coloré selon le niveau ; « en attente » si le score n'est pas encore calculé. */
@Component({
  selector: 'app-score-badge',
  imports: [DecimalPipe],
  templateUrl: './score-badge.html',
})
export class ScoreBadge {
  readonly score = input<number | null | undefined>(null);

  protected readonly tone = computed(() => {
    const s = this.score();
    if (s === null || s === undefined) {
      return 'secondary';
    }
    return s >= 70 ? 'success' : s >= 40 ? 'warning' : 'danger';
  });
}
