import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../api/api-error';
import { BankApi } from '../api/bank-api';
import { formatMoney, parseAmount } from '../domain/format';
import { I18n, TPipe } from '../i18n/i18n';
import { Account, Entry } from '../models';
import { EntryList } from './entry-list';
import { MoneyPipe } from './pipes';

@Component({
  selector: 'app-home',
  imports: [ReactiveFormsModule, RouterLink, TPipe, MoneyPipe, EntryList],
  template: `
    <section class="page">
      @if (loadError()) {
        <div class="alert error" role="alert">{{ loadError() }}</div>
      }
      @if (account(); as a) {
        <div class="balance-card">
          <div class="small">{{ 'home.hello' | t: { name: a.holderName } }}</div>
          <div class="small muted-light">{{ 'home.accountLine' | t: { branch: a.branch, account: a.account } }}</div>
          <div class="balance-label">{{ 'home.balance' | t }}</div>
          <div class="balance" data-testid="balance">{{ a.balance | money }}</div>
          <div class="row">
            <a class="button light" routerLink="/pix">{{ 'home.payPix' | t }}</a>
            <a class="button ghost" routerLink="/statement">{{ 'home.statement' | t }}</a>
          </div>
        </div>
        <div class="grid">
          <div class="card">
            <h2>{{ 'home.recent' | t }}</h2>
            <app-entry-list [entries]="recent()" />
            @if (!recent().length) {
              <p class="muted">{{ 'statement.empty' | t }}</p>
            }
            <a routerLink="/statement" class="small">{{ 'home.seeAll' | t }}</a>
          </div>
          <div class="card">
            <h2>{{ 'home.depositTitle' | t }}</h2>
            <p class="muted small">{{ 'home.depositText' | t }}</p>
            <form class="row" (submit)="$event.preventDefault(); deposit()" novalidate>
              <div class="field grow">
                <label for="amount">{{ 'home.depositAmount' | t }}</label>
                <input id="amount" [formControl]="amount" inputmode="decimal" placeholder="100,00">
              </div>
              <button type="submit" class="secondary" [disabled]="depositing()">{{ 'home.depositSubmit' | t }}</button>
            </form>
            @if (depositMessage()) {
              <div class="alert" [class]="depositOk() ? 'alert success' : 'alert error'" role="status">{{ depositMessage() }}</div>
            }
          </div>
        </div>
      } @else if (!loadError()) {
        <p class="muted">{{ 'common.loading' | t }}</p>
      }
    </section>`,
})
export class Home implements OnInit {
  private readonly api = inject(BankApi);
  private readonly i18n = inject(I18n);

  readonly account = signal<Account | null>(null);
  readonly recent = signal<Entry[]>([]);
  readonly loadError = signal('');
  readonly amount = new FormControl('', { nonNullable: true });
  readonly depositing = signal(false);
  readonly depositMessage = signal('');
  readonly depositOk = signal(false);

  ngOnInit(): void {
    this.load();
  }

  deposit(): void {
    const value = parseAmount(this.amount.value);
    if (value == null) {
      this.depositOk.set(false);
      this.depositMessage.set(this.i18n.t('home.invalidAmount'));
      return;
    }
    this.depositing.set(true);
    this.api.deposit(value).subscribe({
      next: entry => {
        this.depositing.set(false);
        this.depositOk.set(true);
        this.depositMessage.set(this.i18n.t('home.depositDone', { amount: formatMoney(entry.amount) }));
        this.amount.reset();
        this.load();
      },
      error: error => {
        this.depositing.set(false);
        this.depositOk.set(false);
        this.depositMessage.set(errorMessage(this.i18n, error));
      },
    });
  }

  private load(): void {
    this.api.account().subscribe({
      next: account => this.account.set(account),
      error: error => this.loadError.set(errorMessage(this.i18n, error)),
    });
    this.api.statement(0, 5).subscribe({ next: page => this.recent.set(page.items), error: () => this.recent.set([]) });
  }
}
