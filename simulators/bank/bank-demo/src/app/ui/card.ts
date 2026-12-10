import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { errorMessage, toApiError } from '../api/api-error';
import { BankApi } from '../api/bank-api';
import { I18n, TPipe } from '../i18n/i18n';
import { Card, IssuedCard } from '../models';

type Action = 'issue' | 'block' | 'unblock';

/** "1234567890123456" -> "1234 5678 9012 3456". */
export function groupDigits(number: string): string {
  return number.replace(/(\d{4})(?=\d)/g, '$1 ');
}

/**
 * Virtual debit card of the account (spec 043): issued with the password, the full number and the CVV are shown only
 * in the answer of the issue (the bank keeps only their hashes); then only the masked card, blocked or unblocked with
 * the password. A new card cancels the old one.
 */
@Component({
  selector: 'app-card',
  imports: [ReactiveFormsModule, TPipe],
  template: `
    <section class="page narrow">
      <h1>{{ 'card.title' | t }}</h1>
      <p class="lead">{{ 'card.lead' | t }}</p>
      @if (loading()) {
        <p class="muted">{{ 'common.loading' | t }}</p>
      } @else if (issued(); as c) {
        <div class="vcard" data-testid="issued">
          <div class="brand">Banco Demo · {{ 'card.title' | t }}</div>
          <div class="number mono" data-testid="number">{{ group(c.number) }}</div>
          <div class="vrow">
            <div><span>{{ 'card.holder' | t }}</span>{{ c.holderName }}</div>
            <div><span>{{ 'card.expiry' | t }}</span>{{ c.expiry }}</div>
            <div><span>{{ 'card.cvv' | t }}</span><b data-testid="cvv">{{ c.cvv }}</b></div>
          </div>
        </div>
        <div class="alert info"><b>{{ 'card.onceTitle' | t }}</b> {{ 'card.onceText' | t }}</div>
        <div class="row">
          <button type="button" class="secondary" (click)="copy(c.number)">{{ 'card.copy' | t }}</button>
          <span class="spacer"></span>
          <button type="button" data-testid="done" (click)="done()">{{ 'card.done' | t }}</button>
        </div>
        @if (info()) { <p class="muted small">{{ info() }}</p> }
      } @else {
        @if (card(); as c) {
          <div class="vcard" [class.blocked]="c.status === 'BLOCKED'" data-testid="masked">
            <div class="brand">Banco Demo · {{ 'card.title' | t }}</div>
            <div class="number mono">{{ 'card.masked' | t: { last4: c.last4 } }}</div>
            <div class="vrow">
              <div><span>{{ 'card.holder' | t }}</span>{{ c.holderName }}</div>
              <div><span>{{ 'card.expiry' | t }}</span>{{ c.expiry }}</div>
              <div><span>&nbsp;</span><b data-testid="status">{{ 'card.status.' + c.status | t }}</b></div>
            </div>
          </div>
        } @else {
          <div class="card"><p data-testid="none">{{ 'card.none' | t }}</p></div>
        }
        @if (action(); as a) {
          <form class="card" (submit)="$event.preventDefault(); confirm()" novalidate>
            @if (a === 'issue' && card()) { <p class="muted small">{{ 'card.reissueHint' | t }}</p> }
            <div class="field">
              <label for="password">{{ 'card.password' | t }}</label>
              <input id="password" type="password" [formControl]="password" autocomplete="current-password" maxlength="64">
            </div>
            @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
            <div class="row">
              <button type="button" class="secondary" (click)="action.set(null)" [disabled]="busy()">{{ 'card.cancel' | t }}</button>
              <span class="spacer"></span>
              <button type="submit" [disabled]="busy()">{{ 'card.confirm' | t }}</button>
            </div>
          </form>
        } @else {
          @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
          <div class="row">
            @if (card(); as c) {
              <button type="button" class="secondary" data-testid="toggle"
                      (click)="ask(c.status === 'BLOCKED' ? 'unblock' : 'block')">
                {{ (c.status === 'BLOCKED' ? 'card.unblock' : 'card.block') | t }}</button>
            }
            <span class="spacer"></span>
            <button type="button" data-testid="issue" (click)="ask('issue')">
              {{ (card() ? 'card.reissue' : 'card.issue') | t }}</button>
          </div>
        }
      }
    </section>`,
  styles: `
    .vcard { background: linear-gradient(135deg, var(--primary-dark), #4F46E5); color: #fff; border-radius: var(--radius); padding: 1.4rem;
      margin-bottom: 1rem; box-shadow: var(--shadow); max-width: 420px; }
    .vcard.blocked { filter: grayscale(.85); }
    .vcard .brand { font-size: .85rem; opacity: .85; }
    .vcard .number { font-size: 1.45rem; letter-spacing: .08em; margin: 1.4rem 0 1rem; }
    .vcard .vrow { display: flex; gap: 1.4rem; font-size: .95rem; }
    .vcard .vrow span { display: block; font-size: .7rem; opacity: .75; text-transform: uppercase; }
  `,
})
export class CardPage implements OnInit {
  private readonly api = inject(BankApi);
  private readonly i18n = inject(I18n);

  readonly loading = signal(true);
  readonly card = signal<Card | null>(null);
  readonly issued = signal<IssuedCard | null>(null);
  readonly action = signal<Action | null>(null);
  readonly password = new FormControl('', { nonNullable: true });
  readonly busy = signal(false);
  readonly error = signal('');
  readonly info = signal('');

  ngOnInit(): void {
    this.load();
  }

  protected group(number: string): string {
    return groupDigits(number);
  }

  ask(action: Action): void {
    this.password.reset();
    this.error.set('');
    this.action.set(action);
  }

  confirm(): void {
    const action = this.action();
    if (!action) {
      return;
    }
    if (!this.password.value) {
      this.error.set(this.i18n.t('card.passwordRequired'));
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const done = {
      error: (error: unknown) => {
        this.busy.set(false);
        this.password.reset();
        this.error.set(errorMessage(this.i18n, error));
      },
    };
    if (action === 'issue') {
      this.api.issueCard(this.password.value).subscribe({
        ...done,
        next: card => {
          this.busy.set(false);
          this.action.set(null);
          this.issued.set(card);
          this.card.set({ last4: card.last4, expiry: card.expiry, status: card.status, holderName: card.holderName });
        },
      });
    } else {
      this.api.blockCard(this.password.value, action === 'block').subscribe({
        ...done,
        next: card => {
          this.busy.set(false);
          this.action.set(null);
          this.card.set(card);
        },
      });
    }
  }

  copy(number: string): void {
    navigator.clipboard?.writeText(number).then(() => this.info.set(this.i18n.t('card.copied')), () => undefined);
  }

  /** The full number and the CVV leave the screen for good. */
  done(): void {
    this.issued.set(null);
    this.info.set('');
  }

  private load(): void {
    this.api.card().subscribe({
      next: card => {
        this.card.set(card);
        this.loading.set(false);
      },
      error: error => {
        this.loading.set(false);
        if (toApiError(error).errorCode !== 14026) {
          this.error.set(errorMessage(this.i18n, error));
        }
      },
    });
  }
}
