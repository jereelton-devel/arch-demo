import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TPipe } from './i18n/i18n';

/** Frame of the Cine Demo site: brand, fixed demo band, main navigation. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TPipe],
  template: `
    <div class="demo-band" role="note">{{ 'app.demoBand' | t }}</div>
    <header class="header">
      <div class="header-inner">
        <a routerLink="/" class="brand-link">
          <span class="logo" aria-hidden="true">🎟</span>
          <span><span class="brand">{{ 'app.title' | t }}</span><span class="subtitle">{{ 'app.subtitle' | t }}</span></span>
        </a>
        <span class="spacer"></span>
        <nav class="main-nav">
          <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">{{ 'nav.home' | t }}</a>
          <a routerLink="/pix" routerLinkActive="active">{{ 'nav.pix' | t }}</a>
          <a routerLink="/admin" routerLinkActive="active">{{ 'nav.backOffice' | t }}</a>
        </nav>
      </div>
    </header>
    <main><router-outlet /></main>
    <footer class="footer muted small">{{ 'app.footer' | t }}</footer>`,
  styles: `
    .demo-band { background: var(--accent); color: #fff; text-align: center; font-size: .85rem; font-weight: 600; padding: .4rem 1rem; }
    .header { background: var(--primary); color: #fff; }
    .header-inner { max-width: 1100px; margin: 0 auto; padding: .75rem 1rem; display: flex; align-items: center; gap: 1rem; flex-wrap: wrap; }
    .brand-link { display: flex; gap: .6rem; align-items: center; color: #fff; text-decoration: none; }
    .logo { font-size: 1.8rem; }
    .brand { font-size: 1.35rem; display: block; }
    .subtitle { font-size: .8rem; opacity: .85; display: block; }
    .main-nav { display: flex; gap: .25rem; flex-wrap: wrap; }
    .main-nav a { color: #fff; text-decoration: none; padding: .45rem .75rem; border-radius: 8px; font-weight: 600; opacity: .9; }
    .main-nav a.active, .main-nav a:hover { background: rgba(255, 255, 255, .16); opacity: 1; }
    .footer { text-align: center; padding: 1.5rem 1rem 2rem; }`,
})
export class App {}
