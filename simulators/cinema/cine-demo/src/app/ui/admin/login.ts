import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { errorMessage } from '../../api/api-error';
import { ApiKeyStore } from '../../api/api-key';
import { PartnerApi } from '../../api/partner-api';
import { environment } from '../../../environments/environment';
import { I18n, TPipe } from '../../i18n/i18n';

/** Back-office access: the key of the partner system (X-Api-Key), checked by reading the showtimes. */
@Component({
  selector: 'app-login',
  imports: [FormsModule, TPipe],
  template: `
    <section class="page narrow">
      <form class="card" (ngSubmit)="enter()">
        <h1>{{ 'login.title' | t }}</h1>
        <p class="lead">{{ 'login.lead' | t }}</p>
        <div class="field">
          <label for="api-key">{{ 'login.key' | t }}</label>
          <input id="api-key" name="key" class="mono" autocomplete="off" [(ngModel)]="key" />
        </div>
        @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
        <button type="submit" class="full" [disabled]="busy() || !key.trim()">{{ 'login.enter' | t }}</button>
      </form>
    </section>`,
})
export class Login {
  readonly next = input<string | undefined>();
  protected key = environment.demoApiKey;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly store = inject(ApiKeyStore);
  private readonly api = inject(PartnerApi);
  private readonly router = inject(Router);
  private readonly i18n = inject(I18n);

  protected enter(): void {
    this.busy.set(true);
    this.error.set(null);
    this.store.set(this.key);
    this.api.showtimes().subscribe({
      next: () => {
        this.busy.set(false);
        void this.router.navigateByUrl(this.next() || '/admin/showtimes');
      },
      error: error => {
        this.busy.set(false);
        this.store.clear();
        this.error.set(errorMessage(this.i18n, error));
      },
    });
  }
}
