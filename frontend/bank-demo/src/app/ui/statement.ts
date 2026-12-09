import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { errorMessage } from '../api/api-error';
import { BankApi } from '../api/bank-api';
import { I18n, TPipe } from '../i18n/i18n';
import { Entry } from '../models';
import { EntryList } from './entry-list';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-statement',
  imports: [TPipe, EntryList],
  template: `
    <section class="page narrow">
      <h1>{{ 'statement.title' | t }}</h1>
      @if (error()) {
        <div class="alert error" role="alert">{{ error() }}</div>
      }
      <div class="card">
        <app-entry-list [entries]="entries()" />
        @if (loaded() && !entries().length) {
          <p class="muted">{{ 'statement.empty' | t }}</p>
        }
        @if (pages() > 1) {
          <div class="row pager">
            <button type="button" class="secondary small" (click)="go(page() - 1)" [disabled]="page() === 0">{{ 'statement.previous' | t }}</button>
            <span class="spacer muted small center">{{ 'statement.page' | t: { page: page() + 1, pages: pages() } }}</span>
            <button type="button" class="secondary small" (click)="go(page() + 1)" [disabled]="page() + 1 >= pages()">{{ 'statement.next' | t }}</button>
          </div>
        }
      </div>
    </section>`,
})
export class Statement implements OnInit {
  private readonly api = inject(BankApi);
  private readonly i18n = inject(I18n);

  readonly entries = signal<Entry[]>([]);
  readonly total = signal(0);
  readonly page = signal(0);
  readonly loaded = signal(false);
  readonly error = signal('');
  readonly pages = computed(() => Math.ceil(this.total() / PAGE_SIZE));

  ngOnInit(): void {
    this.go(0);
  }

  go(page: number): void {
    this.api.statement(page, PAGE_SIZE).subscribe({
      next: result => {
        this.page.set(page);
        this.entries.set(result.items);
        this.total.set(result.total);
        this.loaded.set(true);
      },
      error: error => this.error.set(errorMessage(this.i18n, error)),
    });
  }
}
