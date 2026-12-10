import { Component, input } from '@angular/core';
import { TPipe } from '../i18n/i18n';
import { CheckoutCharge } from '../models';
import { DateTimePipe, MoneyPipe } from './pipes';

/** What the customer is paying: movie, room, session, seats and amount. */
@Component({
  selector: 'app-charge-summary',
  imports: [TPipe, MoneyPipe, DateTimePipe],
  template: `
    <div class="summary">
      <h2>{{ 'checkout.summary' | t }}</h2>
      <p class="muted small">{{ 'checkout.payTo' | t: { partner: charge().partnerName } }}</p>
      <dl>
        <dt>{{ 'common.movie' | t }}</dt><dd>{{ charge().movieTitle }}</dd>
        <dt>{{ 'common.room' | t }}</dt><dd>{{ charge().room }}</dd>
        <dt>{{ 'common.session' | t }}</dt><dd>{{ charge().startsAt | dateTime }}</dd>
        <dt>{{ 'common.seats' | t }}</dt><dd>{{ charge().seats.join(', ') }}</dd>
        <dt>{{ 'common.method' | t }}</dt><dd>{{ 'method.' + charge().method | t }}</dd>
      </dl>
      <p class="total" data-testid="total">{{ charge().amount | money }}</p>
    </div>`,
})
export class ChargeSummary {
  readonly charge = input.required<CheckoutCharge>();
}
