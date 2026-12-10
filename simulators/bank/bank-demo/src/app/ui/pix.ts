import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../api/api-error';
import { BankApi } from '../api/bank-api';
import { newIdempotencyKey } from '../domain/format';
import { I18n, TPipe } from '../i18n/i18n';
import { Account, PixPayment, PixPreview } from '../models';
import { DateTimePipe, MoneyPipe } from './pipes';

type Step = 'code' | 'confirm' | 'result';

/**
 * PIX "copia e cola" (spec 042): the bank reads the charge at the receiver (who and how much), the customer confirms
 * with the password, the bank debits and tells the receiver. One idempotency key per confirmation screen, so sending
 * it again (no answer, double click) pays only once.
 */
@Component({
  selector: 'app-pix',
  imports: [ReactiveFormsModule, RouterLink, TPipe, MoneyPipe, DateTimePipe],
  template: `
    <section class="page narrow">
      <h1>{{ 'pix.title' | t }}</h1>
      @switch (step()) {
        @case ('code') {
          <p class="lead">{{ 'pix.lead' | t }}</p>
          <form class="card" (submit)="$event.preventDefault(); find()" novalidate>
            <div class="field">
              <label for="code">{{ 'pix.code' | t }}</label>
              <textarea id="code" rows="3" class="mono" [formControl]="code" maxlength="200"></textarea>
            </div>
            @if (error()) {
              <div class="alert error" role="alert">{{ error() }}</div>
            }
            <button type="submit" class="full" [disabled]="busy()">{{ 'pix.find' | t }}</button>
          </form>
        }
        @case ('confirm') {
          @if (preview(); as p) {
            <form class="card summary" (submit)="$event.preventDefault(); pay()" novalidate>
              <h2>{{ 'pix.confirmTitle' | t }}</h2>
              <dl>
                <dt>{{ 'pix.receiver' | t }}</dt><dd data-testid="receiver">{{ p.receiverName }}</dd>
                @if (p.description) {
                  <dt>{{ 'pix.description' | t }}</dt><dd>{{ p.description }}</dd>
                }
                @if (p.expiresAt) {
                  <dt>{{ 'pix.expiresAt' | t }}</dt><dd>{{ p.expiresAt | dateTime }}</dd>
                }
                @if (account(); as a) {
                  <dt>{{ 'pix.balance' | t }}</dt><dd>{{ a.balance | money }}</dd>
                }
              </dl>
              <p class="total" data-testid="amount">{{ p.amount | money }}</p>
              <div class="field">
                <label for="password">{{ 'pix.password' | t }}</label>
                <input id="password" type="password" [formControl]="password" autocomplete="current-password" maxlength="64">
              </div>
              @if (error()) {
                <div class="alert error" role="alert">{{ error() }}</div>
              }
              <div class="row">
                <button type="button" class="secondary" (click)="restart()" [disabled]="busy()">{{ 'pix.back' | t }}</button>
                <span class="spacer"></span>
                <button type="submit" [disabled]="busy()">{{ 'pix.pay' | t: { amount: (p.amount | money) } }}</button>
              </div>
            </form>
          }
        }
        @case ('result') {
          @if (payment(); as r) {
            <div class="card result" [attr.data-testid]="'result-' + r.status">
              @switch (r.status) {
                @case ('SETTLED') {
                  <div class="icon" aria-hidden="true">✅</div>
                  <h2>{{ 'pix.settledTitle' | t }}</h2>
                  <p>{{ 'pix.settledText' | t: { receiver: r.receiverName } }}</p>
                }
                @case ('PENDING_NOTICE') {
                  <div class="icon" aria-hidden="true">⏳</div>
                  <h2>{{ 'pix.pendingTitle' | t }}</h2>
                  <p>{{ 'pix.pendingText' | t: { receiver: r.receiverName } }}</p>
                }
                @default {
                  <div class="icon" aria-hidden="true">↩️</div>
                  <h2>{{ 'pix.returnedTitle' | t }}</h2>
                  <p>{{ 'pix.returnedText' | t: { receiver: r.receiverName, reason: ('reason.' + r.returnReason | t) } }}</p>
                }
              }
            </div>
            <div class="card summary">
              <h2>{{ 'pix.receipt' | t }}</h2>
              <dl>
                <dt>{{ 'pix.receiver' | t }}</dt><dd>{{ r.receiverName }}</dd>
                <dt>{{ 'pix.amount' | t }}</dt><dd>{{ r.amount | money }}</dd>
                @if (r.description) {
                  <dt>{{ 'pix.description' | t }}</dt><dd>{{ r.description }}</dd>
                }
                <dt>{{ 'pix.paidAt' | t }}</dt><dd>{{ r.createdAt | dateTime }}</dd>
                <dt>{{ 'pix.endToEndId' | t }}</dt><dd class="mono">{{ r.endToEndId }}</dd>
              </dl>
            </div>
            <div class="row">
              <button type="button" class="secondary" (click)="restart()">{{ 'pix.another' | t }}</button>
              <span class="spacer"></span>
              <a class="button" routerLink="/">{{ 'pix.home' | t }}</a>
            </div>
          }
        }
      }
    </section>`,
})
export class Pix {
  private readonly api = inject(BankApi);
  private readonly i18n = inject(I18n);

  readonly step = signal<Step>('code');
  readonly code = new FormControl('', { nonNullable: true });
  readonly password = new FormControl('', { nonNullable: true });
  readonly preview = signal<PixPreview | null>(null);
  readonly account = signal<Account | null>(null);
  readonly payment = signal<PixPayment | null>(null);
  readonly busy = signal(false);
  readonly error = signal('');
  private idempotencyKey = '';

  find(): void {
    const code = this.code.value.trim();
    if (!code) {
      this.error.set(this.i18n.t('pix.codeRequired'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.api.preview(code).subscribe({
      next: preview => {
        this.busy.set(false);
        this.preview.set(preview);
        this.password.reset();
        this.idempotencyKey = newIdempotencyKey();
        this.step.set('confirm');
        this.api.account().subscribe({ next: account => this.account.set(account), error: () => this.account.set(null) });
      },
      error: error => this.fail(error),
    });
  }

  pay(): void {
    if (!this.password.value) {
      this.error.set(this.i18n.t('pix.passwordRequired'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.api.pay(this.code.value, this.password.value, this.idempotencyKey).subscribe({
      next: payment => {
        this.busy.set(false);
        this.payment.set(payment);
        this.step.set('result');
      },
      error: error => {
        this.password.reset();
        this.fail(error);
      },
    });
  }

  restart(): void {
    this.step.set('code');
    this.code.reset();
    this.password.reset();
    this.preview.set(null);
    this.payment.set(null);
    this.error.set('');
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(errorMessage(this.i18n, error));
  }
}
