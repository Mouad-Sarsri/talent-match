import { Component, computed, input } from '@angular/core';

import { ApplicationStatus } from '../../core/models/enums';
import { LabelPipe } from '../pipes/label-pipe';

const TONES: Record<ApplicationStatus, string> = {
  SUBMITTED: 'secondary',
  VIEWED: 'info',
  INTERVIEW: 'primary',
  REJECTED: 'danger',
  ACCEPTED: 'success',
};

@Component({
  selector: 'app-status-badge',
  imports: [LabelPipe],
  templateUrl: './status-badge.html',
})
export class StatusBadge {
  readonly status = input.required<ApplicationStatus>();
  protected readonly tone = computed(() => TONES[this.status()]);
}
