import { Component, inject } from '@angular/core';

import { ToastService } from '../../core/notifications/toast-service';

@Component({
  selector: 'app-toast-container',
  templateUrl: './toast-container.html',
})
export class ToastContainer {
  protected readonly toasts = inject(ToastService);
}
