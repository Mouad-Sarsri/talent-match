import { Pipe, PipeTransform } from '@angular/core';

const DAY_MS = 24 * 60 * 60 * 1000;

/** Date relative en français : « Aujourd'hui », « Hier », « Il y a 3 j », « Il y a 2 sem. », puis la date. */
@Pipe({ name: 'timeAgo' })
export class TimeAgoPipe implements PipeTransform {
  transform(value: string | Date | null | undefined): string {
    if (!value) {
      return '';
    }
    const date = new Date(value);
    const days = Math.floor((Date.now() - date.getTime()) / DAY_MS);
    if (days <= 0) {
      return 'Aujourd\'hui';
    }
    if (days === 1) {
      return 'Hier';
    }
    if (days < 7) {
      return `Il y a ${days} j`;
    }
    if (days < 35) {
      return `Il y a ${Math.floor(days / 7)} sem.`;
    }
    return date.toLocaleDateString('fr-FR');
  }
}
