import { Component, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { environment } from '../../environments/environment';
import { errorMessage } from '../api/api-error';
import { BankApi } from '../api/bank-api';
import { SessionStore } from '../api/session-store';
import { I18n, TPipe } from '../i18n/i18n';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, TPipe],
  template: `
    <section class="page narrow">
      <div class="card">
        <h1>{{ 'login.title' | t }}</h1>
        <p class="lead small">{{ 'login.lead' | t }}</p>
        @if (expired()) {
          <div class="alert info">{{ 'login.expired' | t }}</div>
        }
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="fields">
            <div class="field">
              <label for="branch">{{ 'login.branch' | t }}</label>
              <input id="branch" formControlName="branch" inputmode="numeric" autocomplete="off" maxlength="4">
            </div>
            <div class="field">
              <label for="account">{{ 'login.account' | t }}</label>
              <input id="account" formControlName="account" autocomplete="username" maxlength="10">
            </div>
          </div>
          <div class="field">
            <label for="password">{{ 'login.password' | t }}</label>
            <input id="password" type="password" formControlName="password" autocomplete="current-password" maxlength="64">
          </div>
          @if (error()) {
            <div class="alert error" role="alert">{{ error() }}</div>
          }
          <button type="submit" class="full" [disabled]="sending()">{{ 'login.submit' | t }}</button>
        </form>
      </div>
    </section>`,
})
export class Login {
  private readonly api = inject(BankApi);
  private readonly store = inject(SessionStore);
  private readonly router = inject(Router);
  private readonly i18n = inject(I18n);

  /** ?expired=1 when the bank ended the session. */
  readonly expired = input<string | undefined>();
  readonly sending = signal(false);
  readonly error = signal('');
  readonly form = new FormGroup({
    branch: new FormControl(environment.demoBranch, { nonNullable: true, validators: Validators.required }),
    account: new FormControl(environment.demoAccount, { nonNullable: true, validators: Validators.required }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required }),
  });

  submit(): void {
    if (this.form.invalid) {
      this.error.set(this.i18n.t('login.required'));
      return;
    }
    const { branch, account, password } = this.form.getRawValue();
    this.sending.set(true);
    this.error.set('');
    this.api.login(branch, account, password).subscribe({
      next: session => {
        this.store.start(session);
        void this.router.navigate(['/']);
      },
      error: error => {
        this.sending.set(false);
        this.form.controls.password.reset();
        this.error.set(errorMessage(this.i18n, error));
      },
    });
  }
}
