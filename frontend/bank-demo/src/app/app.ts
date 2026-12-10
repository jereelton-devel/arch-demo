import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { BankApi } from './api/bank-api';
import { SessionStore } from './api/session-store';
import { TPipe } from './i18n/i18n';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TPipe],
  template: `
    <div class="demo-band" role="note">{{ 'app.demoBand' | t }}</div>
    <header class="header">
      <div class="header-inner">
        <a routerLink="/" class="brand-link">
          <span class="logo" aria-hidden="true">🏦</span>
          <span><span class="brand">{{ 'app.title' | t }}</span><span class="subtitle">{{ 'app.subtitle' | t }}</span></span>
        </a>
        <span class="spacer"></span>
        @if (store.loggedIn()) {
          <nav class="main-nav">
            <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">{{ 'nav.home' | t }}</a>
            <a routerLink="/pix" routerLinkActive="active">{{ 'nav.pix' | t }}</a>
            <a routerLink="/card" routerLinkActive="active">{{ 'nav.card' | t }}</a>
            <a routerLink="/statement" routerLinkActive="active">{{ 'nav.statement' | t }}</a>
            <button type="button" class="link" (click)="logout()">{{ 'nav.logout' | t }}</button>
          </nav>
        }
      </div>
    </header>
    <main><router-outlet /></main>
    <footer class="footer muted small">{{ 'app.footer' | t }}</footer>`,
})
export class App {
  protected readonly store = inject(SessionStore);
  private readonly api = inject(BankApi);
  private readonly router = inject(Router);

  logout(): void {
    const leave = () => {
      this.store.end();
      void this.router.navigate(['/login']);
    };
    this.api.logout().subscribe({ next: leave, error: leave });
  }
}
