import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ApiKeyStore } from '../../api/api-key';
import { PartnerApi } from '../../api/partner-api';
import { cinemaPlace } from '../../domain/cinema';
import { TPipe } from '../../i18n/i18n';

/** Back-office of the cinema: tabs and the access key. */
@Component({
  selector: 'app-admin-layout',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, TPipe],
  template: `
    <nav class="tabs" aria-label="Back-office">
      <div class="tabs-inner">
        <a routerLink="showtimes" routerLinkActive="active">{{ 'nav.showtimes' | t }}</a>
        <a routerLink="charges" routerLinkActive="active">{{ 'nav.charges' | t }}</a>
        <a routerLink="events" routerLinkActive="active">{{ 'nav.events' | t }}</a>
        <a routerLink="demo" routerLinkActive="active">{{ 'nav.demo' | t }}</a>
        <span class="spacer"></span>
        @if (cinema()) {
          <span class="cinema" data-testid="cinema">
            {{ 'admin.cinema' | t: { name: cinema() } }}
            @if (place()) { <span class="place" data-testid="cinema-place">· {{ place() }}</span> }
          </span>
        }
        <button type="button" class="small secondary" (click)="logout()">{{ 'nav.logout' | t }}</button>
      </div>
    </nav>
    <router-outlet />`,
  styles: `
    .tabs { background: var(--surface); border-bottom: 1px solid var(--border); }
    .tabs-inner { max-width: 1100px; margin: 0 auto; padding: 0 1rem; display: flex; gap: .25rem; align-items: center; overflow-x: auto; }
    .tabs a { padding: .8rem .9rem; text-decoration: none; color: var(--muted); font-weight: 600; border-bottom: 3px solid transparent; white-space: nowrap; }
    .tabs a.active { color: var(--primary); border-bottom-color: var(--accent); }
    .cinema { color: var(--muted); font-weight: 600; white-space: nowrap; margin-right: .5rem; }
    .place { color: var(--text); font-weight: 600; }`,
})
export class AdminLayout implements OnInit {
  /** Cinema of the key used (spec 036: the simulator serves several cinemas, the key chooses the one). */
  protected readonly cinema = signal<string | null>(null);
  /** Where that cinema is (district, city and state), so it is clear which cinema the key opens. */
  protected readonly place = signal<string | null>(null);
  private readonly store = inject(ApiKeyStore);
  private readonly router = inject(Router);
  private readonly api = inject(PartnerApi);

  ngOnInit(): void {
    this.api.settings().subscribe({
      next: settings => {
        this.cinema.set(settings.cinemaName ?? settings.cinemaCode ?? null);
        this.place.set(cinemaPlace(settings));
      },
      error: () => {
        this.cinema.set(null);
        this.place.set(null);
      },
    });
  }

  protected logout(): void {
    this.store.clear();
    void this.router.navigate(['/']);
  }
}
