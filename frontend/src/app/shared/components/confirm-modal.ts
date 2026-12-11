import { Component, input, output } from '@angular/core';

/** Boîte de confirmation Bootstrap (sans le JavaScript de Bootstrap : l'ouverture est pilotée par `open`). */
@Component({
  selector: 'app-confirm-modal',
  templateUrl: './confirm-modal.html',
})
export class ConfirmModal {
  readonly open = input(false);
  readonly title = input.required<string>();
  readonly message = input('');
  readonly confirmLabel = input('Confirmer');
  readonly danger = input(false);
  readonly busy = input(false);
  readonly confirmed = output<void>();
  readonly cancelled = output<void>();
}
