import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';

import { ScoreDetails } from '../../core/models/application.model';

interface ScorePart {
  label: string;
  value: number | null;
  weight: number | null;
}

/** Explication d'un score (F-MATCH-05) : poids de chaque composante, compétences communes et manquantes. */
@Component({
  selector: 'app-score-details',
  imports: [DecimalPipe],
  templateUrl: './score-details.html',
})
export class ScoreDetailsView {
  readonly details = input.required<ScoreDetails>();

  protected readonly parts = computed<ScorePart[]>(() => {
    const d = this.details();
    return [
      { label: 'Sens du CV vs de l\'offre', value: d.semanticScore, weight: d.weights['semantic'] ?? null },
      { label: 'Compétences', value: d.skillsScore, weight: d.weights['skills'] ?? null },
      { label: 'Expérience', value: d.experienceScore, weight: d.weights['experience'] ?? null },
    ];
  });
}
