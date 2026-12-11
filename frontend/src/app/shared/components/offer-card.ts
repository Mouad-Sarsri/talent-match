import { CurrencyPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { Offer } from '../../core/models/offer.model';
import { companyHue, initials } from '../company-hue';
import { LabelPipe } from '../pipes/label-pipe';
import { TimeAgoPipe } from '../pipes/time-ago-pipe';

@Component({
  selector: 'app-offer-card',
  imports: [RouterLink, CurrencyPipe, LabelPipe, TimeAgoPipe],
  templateUrl: './offer-card.html',
  styleUrl: './offer-card.scss',
})
export class OfferCard {
  readonly offer = input.required<Offer>();

  protected readonly initials = computed(() => initials(this.offer().companyName));
  protected readonly hue = computed(() => companyHue(this.offer().companyName));
}
