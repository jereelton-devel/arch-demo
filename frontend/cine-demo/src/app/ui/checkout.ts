import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { errorMessage, toApiError } from '../api/api-error';
import { CheckoutApi } from '../api/checkout-api';
import { CardField, TEST_CARDS, formatCardNumber, formatExpiry, invalidCardFields } from '../domain/card';
import { I18n, TPipe } from '../i18n/i18n';
import { CheckoutCharge } from '../models';
import { ChargeSummary } from './charge-summary';
import { Countdown } from './countdown';
import { MoneyPipe } from './pipes';

/**
 * Card checkout page of the partner (spec 034), opened by the checkoutUrl the CineGate app shows. The card goes only
 * to the partner (simulator), which decides the outcome by the test cards and keeps nothing of it. A debit card
 * (spec 043) is authorized by the bank of the card; a decline shows the reason and keeps the form to try again.
 */
@Component({
  selector: 'app-checkout',
  imports: [ReactiveFormsModule, TPipe, MoneyPipe, ChargeSummary, Countdown],
  template: `
    <section class="page narrow">
      <h1>{{ (charge()?.method === 'DEBIT_CARD' ? 'checkout.titleDebit' : 'checkout.title') | t }}</h1>
      @if (loading()) {
        <p class="muted">{{ 'common.loading' | t }}</p>
      } @else if (loadError()) {
        <div class="alert error" role="alert">{{ loadError() }}</div>
      } @else if (charge(); as c) {
        @if (c.method === 'PIX') {
          <div class="alert info">{{ 'checkout.isPix' | t }}</div>
        } @else if (c.status === 'PAID') {
          <div class="card result" data-testid="result-paid">
            <div class="icon" aria-hidden="true">✅</div>
            <h2>{{ 'checkout.paidTitle' | t }}</h2>
            <p>{{ 'checkout.paidText' | t }}</p>
            <p class="muted">{{ c.invoiceNumber ? ('checkout.invoice' | t: { number: c.invoiceNumber }) : ('checkout.invoiceLater' | t) }}</p>
          </div>
          <div class="card"><app-charge-summary [charge]="c" /></div>
        } @else if (c.status === 'REFUSED') {
          <div class="card result" data-testid="result-refused">
            <div class="icon" aria-hidden="true">❌</div>
            <h2>{{ 'checkout.refusedTitle' | t }}</h2>
            <p>{{ 'checkout.refusedText' | t }}</p>
          </div>
        } @else if (c.status === 'EXPIRED' || expired()) {
          <div class="card result" data-testid="result-expired">
            <div class="icon" aria-hidden="true">⌛</div>
            <h2>{{ 'checkout.expiredTitle' | t }}</h2>
            <p>{{ 'checkout.expiredText' | t }}</p>
          </div>
        } @else if (c.status === 'REFUNDED') {
          <div class="card result">
            <h2>{{ 'checkout.refundedTitle' | t }}</h2>
            <p>{{ 'checkout.refundedText' | t }}</p>
          </div>
        } @else {
          <div class="card">
            <app-charge-summary [charge]="c" />
            <app-countdown [deadline]="c.expiresAt" (expired)="expired.set(true)" />
          </div>
          <form class="card" [formGroup]="form" (ngSubmit)="pay(c)" novalidate>
            <div class="field">
              <label for="holder">{{ 'checkout.holder' | t }}</label>
              <input id="holder" formControlName="holder" autocomplete="cc-name" [class.invalid]="invalid('holder')"
                     [attr.aria-invalid]="invalid('holder')" />
              @if (invalid('holder')) { <div class="field-error">{{ 'checkout.invalid.holder' | t }}</div> }
            </div>
            <div class="field">
              <label for="number">{{ 'checkout.number' | t }}</label>
              <input id="number" formControlName="number" inputmode="numeric" autocomplete="cc-number"
                     (input)="formatNumber()" [class.invalid]="invalid('number')" [attr.aria-invalid]="invalid('number')" />
              @if (invalid('number')) { <div class="field-error">{{ 'checkout.invalid.number' | t }}</div> }
            </div>
            <div class="fields">
              <div class="field">
                <label for="expiry">{{ 'checkout.expiry' | t }}</label>
                <input id="expiry" formControlName="expiry" inputmode="numeric" autocomplete="cc-exp" placeholder="MM/AA"
                       (input)="formatExpiryInput()" [class.invalid]="invalid('expiry')" [attr.aria-invalid]="invalid('expiry')" />
                @if (invalid('expiry')) { <div class="field-error">{{ 'checkout.invalid.expiry' | t }}</div> }
              </div>
              <div class="field">
                <label for="cvv">{{ 'checkout.cvv' | t }}</label>
                <input id="cvv" formControlName="cvv" inputmode="numeric" autocomplete="cc-csc" maxlength="4"
                       [class.invalid]="invalid('cvv')" [attr.aria-invalid]="invalid('cvv')" />
                @if (invalid('cvv')) { <div class="field-error">{{ 'checkout.invalid.cvv' | t }}</div> }
              </div>
            </div>
            @if (payError()) { <div class="alert error" role="alert">{{ payError() }}</div> }
            <button type="submit" class="accent full" [disabled]="paying()">
              {{ paying() ? ('checkout.paying' | t) : ('checkout.pay' | t: { amount: (c.amount | money) }) }}
            </button>
            <p class="muted small">{{ 'checkout.privacy' | t: { partner: c.partnerName } }}</p>
          </form>
          @if (c.method === 'DEBIT_CARD') {
            <div class="card" data-testid="debit-hint">
              <h3>{{ 'checkout.debitTitle' | t }}</h3>
              <p class="muted small">{{ 'checkout.debitHint' | t }}</p>
            </div>
          } @else {
          <div class="card">
            <h3>{{ 'checkout.testCards' | t }}</h3>
            <ul>
              @for (card of testCards; track card.number) {
                <li><button type="button" class="small secondary" (click)="useTestCard(card.number)">{{ card.number }}</button>
                  {{ 'checkout.testCard.' + card.outcome | t }}</li>
              }
            </ul>
            <p class="muted small">{{ 'checkout.testCardsHint' | t }}</p>
          </div>
          }
        }
      }
    </section>`,
  styles: `ul { padding-left: 1.1rem; } li { margin-bottom: .4rem; }`,
})
export class Checkout implements OnInit {
  readonly chargeId = input.required<string>();
  protected readonly testCards = TEST_CARDS;
  protected readonly charge = signal<CheckoutCharge | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly paying = signal(false);
  protected readonly payError = signal<string | null>(null);
  protected readonly expired = signal(false);
  protected readonly invalidFields = signal<CardField[]>([]);
  protected readonly form = new FormGroup({
    holder: new FormControl('', { nonNullable: true }),
    number: new FormControl('', { nonNullable: true }),
    expiry: new FormControl('', { nonNullable: true }),
    cvv: new FormControl('', { nonNullable: true }),
  });
  private readonly api = inject(CheckoutApi);
  private readonly i18n = inject(I18n);

  ngOnInit(): void {
    this.load();
  }

  protected invalid(field: CardField): boolean {
    return this.invalidFields().includes(field);
  }

  protected formatNumber(): void {
    this.form.controls.number.setValue(formatCardNumber(this.form.controls.number.value), { emitEvent: false });
  }

  protected formatExpiryInput(): void {
    this.form.controls.expiry.setValue(formatExpiry(this.form.controls.expiry.value), { emitEvent: false });
  }

  protected useTestCard(number: string): void {
    this.form.controls.number.setValue(number);
  }

  protected pay(charge: CheckoutCharge): void {
    const card = this.form.getRawValue();
    const invalid = invalidCardFields(card);
    this.invalidFields.set(invalid);
    if (invalid.length) {
      return;
    }
    this.paying.set(true);
    this.payError.set(null);
    const payment = charge.method === 'DEBIT_CARD' ? this.api.payWithDebit(charge.chargeId, card)
      : this.api.payWithCard(charge.chargeId, card);
    payment.subscribe({
      next: result => {
        this.paying.set(false);
        this.form.reset();
        this.charge.set(result);
      },
      error: error => {
        this.paying.set(false);
        const code = toApiError(error).errorCode;
        if (code === 9016 || code === 9017) {
          /*expired or already decided: show the current state instead of the form*/
          this.form.reset();
          this.load();
          return;
        }
        this.payError.set(errorMessage(this.i18n, error));
      },
    });
  }

  private load(): void {
    this.api.charge(this.chargeId()).subscribe({
      next: charge => {
        this.charge.set(charge);
        this.loading.set(false);
      },
      error: error => {
        this.loading.set(false);
        this.loadError.set(toApiError(error).errorCode === 9013 ? this.i18n.t('checkout.notFound')
          : errorMessage(this.i18n, error));
      },
    });
  }
}
