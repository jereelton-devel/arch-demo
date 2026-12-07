import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { errorMessage } from '../api/api-error';
import { CheckoutApi } from '../api/checkout-api';
import { I18n, TPipe } from '../i18n/i18n';
import { CheckoutCharge } from '../models';
import { ChargeSummary } from './charge-summary';
import { Countdown } from './countdown';
import { MoneyPipe } from './pipes';

/**
 * Simulated bank app (spec 034): the customer pastes the PIX "copia e cola" shown in the CineGate app, sees who is
 * being paid and confirms (or refuses). Accepts ?code=... to come with the code filled.
 */
@Component({
  selector: 'app-pix',
  imports: [FormsModule, TPipe, MoneyPipe, ChargeSummary, Countdown],
  template: `
    <section class="page narrow">
      <h1>{{ 'pix.title' | t }}</h1>
      <p class="lead">{{ 'pix.lead' | t }}</p>
      @if (result(); as r) {
        <div class="card result" [attr.data-testid]="'pix-' + r.status">
          @if (r.status === 'PAID') {
            <div class="icon" aria-hidden="true">✅</div>
            <h2>{{ 'pix.paidTitle' | t }}</h2>
            <p>{{ 'pix.paidText' | t: { partner: r.partnerName } }}</p>
          } @else {
            <div class="icon" aria-hidden="true">❌</div>
            <h2>{{ 'pix.refusedTitle' | t }}</h2>
            <p>{{ 'pix.refusedText' | t }}</p>
          }
          <button type="button" class="secondary" (click)="restart()">{{ 'pix.another' | t }}</button>
        </div>
      } @else {
        <form class="card" (ngSubmit)="find()">
          <div class="field">
            <label for="pix-code">{{ 'pix.code' | t }}</label>
            <textarea id="pix-code" name="code" rows="3" class="mono" [(ngModel)]="code"></textarea>
          </div>
          <button type="submit" [disabled]="busy() || !code.trim()">{{ 'pix.find' | t }}</button>
        </form>
        @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
        @if (charge(); as c) {
          <div class="card">
            <h2>{{ 'pix.confirmTitle' | t }}</h2>
            <p>{{ 'pix.payee' | t: { partner: c.partnerName } }}</p>
            <app-charge-summary [charge]="c" />
            @if (c.status === 'PENDING') {
              <app-countdown [deadline]="c.expiresAt" />
              <div class="row" style="margin-top: 1rem">
                <button type="button" class="accent" [disabled]="busy()" (click)="pay(c, true)">
                  {{ 'pix.pay' | t: { amount: (c.amount | money) } }}</button>
                <button type="button" class="danger" [disabled]="busy()" (click)="pay(c, false)">{{ 'pix.refuse' | t }}</button>
              </div>
            } @else {
              <div class="alert warn">{{ 'pix.notPending' | t: { status: ('status.' + c.status | t) } }}</div>
            }
          </div>
        }
      }
    </section>`,
})
export class Pix implements OnInit {
  /** ?code=... (optional) */
  readonly codeParam = input<string | undefined>(undefined, { alias: 'code' });
  protected code = '';
  protected readonly charge = signal<CheckoutCharge | null>(null);
  protected readonly result = signal<CheckoutCharge | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly api = inject(CheckoutApi);
  private readonly i18n = inject(I18n);

  ngOnInit(): void {
    const code = this.codeParam();
    if (code) {
      this.code = code;
      this.find();
    }
  }

  protected find(): void {
    this.busy.set(true);
    this.error.set(null);
    this.charge.set(null);
    this.api.chargeOfPixCode(this.code).subscribe({
      next: charge => {
        this.busy.set(false);
        this.charge.set(charge);
      },
      error: error => {
        this.busy.set(false);
        this.error.set(errorMessage(this.i18n, error));
      },
    });
  }

  protected pay(charge: CheckoutCharge, approved: boolean): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.payWithPix(charge.chargeId, this.code, approved).subscribe({
      next: result => {
        this.busy.set(false);
        this.result.set(result);
      },
      error: error => {
        this.busy.set(false);
        this.error.set(errorMessage(this.i18n, error));
      },
    });
  }

  protected restart(): void {
    this.code = '';
    this.charge.set(null);
    this.result.set(null);
    this.error.set(null);
  }
}
