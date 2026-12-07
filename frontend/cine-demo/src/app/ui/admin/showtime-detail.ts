import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { errorMessage } from '../../api/api-error';
import { PartnerApi } from '../../api/partner-api';
import { mediaKind } from '../../domain/media';
import { AGE_RATINGS, MovieForm, movieDetails, movieForm } from '../../domain/movie';
import { countByStatus, seatRows } from '../../domain/seat-map';
import { I18n, TPipe } from '../../i18n/i18n';
import { BackOfficeReservation, Seat, ShowtimeDetail } from '../../models';
import { DateTimePipe, MoneyPipe, TimePipe } from '../pipes';

/**
 * A showtime in the back-office: room map, box office sale, media and movie sheet shown by the CineGate app (spec 036),
 * reservations (release at the box office), cancel.
 */
@Component({
  selector: 'app-showtime-detail',
  imports: [FormsModule, RouterLink, TPipe, MoneyPipe, DateTimePipe, TimePipe],
  template: `
    <section class="page">
      <a routerLink="/admin/showtimes">← {{ 'showtime.back' | t }}</a>
      @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
      @if (message()) { <div class="alert success" role="status">{{ message() }}</div> }
      @if (showtime(); as s) {
        <div class="row" style="margin-top: .75rem">
          <h1>{{ 'showtime.title' | t: { id: s.id } }} · {{ s.movieTitle }}</h1>
          <span class="badge" [class]="s.status">{{ 'status.' + s.status | t }}</span>
          <span class="spacer"></span>
          <button type="button" class="small secondary" (click)="load()">{{ 'common.refresh' | t }}</button>
          @if (s.status === 'SCHEDULED') {
            <button type="button" class="small danger" [disabled]="busy()" (click)="cancel(s)">{{ 'showtime.cancel' | t }}</button>
          }
        </div>
        <p class="muted">{{ s.room }} · {{ s.startsAt | dateTime }} – {{ s.endsAt | time }} · {{ s.price | money }}</p>
        <div class="card">
          <div class="row">
            <h2>{{ 'showtime.mapTitle' | t }}</h2><span class="spacer"></span>
            <span class="badge">{{ 'showtime.free' | t: { count: counts().AVAILABLE } }}</span>
            <span class="badge RESERVED">{{ 'showtime.reserved' | t: { count: counts().RESERVED } }}</span>
            <span class="badge PAID">{{ 'showtime.sold' | t: { count: counts().SOLD } }}</span>
          </div>
          <div class="screen">{{ 'showtime.screen' | t }}</div>
          <div class="map" role="group" [attr.aria-label]="'showtime.mapTitle' | t">
            @for (row of rows(); track row.row) {
              <div class="seat-row">
                <span class="row-label">{{ row.row }}</span>
                @for (seat of row.seats; track seat.code) {
                  <button type="button" class="seat" [class]="seat.status" [class.selected]="isSelected(seat)"
                          [class.wheelchair]="seat.kind === 'WHEELCHAIR'" [class.companion]="seat.kind === 'COMPANION'"
                          [disabled]="seat.status !== 'AVAILABLE' || s.status !== 'SCHEDULED'"
                          [attr.aria-pressed]="isSelected(seat)" [attr.aria-label]="seatLabel(seat)" [title]="seatLabel(seat)"
                          (click)="toggle(seat)">{{ seat.kind === 'WHEELCHAIR' ? '♿' : seat.code }}</button>
                }
              </div>
            }
          </div>
          <div class="legend muted small">
            <span><i class="dot AVAILABLE"></i>{{ 'seat.AVAILABLE' | t }}</span>
            <span><i class="dot selected"></i>{{ 'seat.selected' | t }}</span>
            <span><i class="dot RESERVED"></i>{{ 'seat.RESERVED' | t }}</span>
            <span><i class="dot SOLD"></i>{{ 'seat.SOLD' | t }}</span>
          </div>
          @if (s.status === 'SCHEDULED') {
            <h3>{{ 'showtime.sellTitle' | t }}</h3>
            <p class="muted small">{{ 'showtime.sellHint' | t }}</p>
            <button type="button" class="accent" [disabled]="busy() || selected().length === 0" (click)="sell(s)">
              {{ 'showtime.sell' | t: { count: selected().length } }}</button>
          }
        </div>
        <form class="card" (ngSubmit)="saveMedia(s)">
          <h2>{{ 'showtime.mediaTitle' | t }}</h2>
          <p class="muted small">{{ 'showtime.mediaHint' | t }}</p>
          <div class="media">
            <div class="field poster-field">
              <label for="md-poster">{{ 'showtime.poster' | t }}</label>
              <input id="md-poster" name="posterUrl" type="url" placeholder="https://" [(ngModel)]="posterUrl" />
              <div class="preview poster">
                @if (posterUrl.trim()) { <img [src]="posterUrl.trim()" [alt]="('showtime.poster' | t) + ' · ' + s.movieTitle" /> }
                @else { <span class="muted small">{{ 'showtime.noMedia' | t }}</span> }
              </div>
            </div>
            <div class="field banner-field">
              <label for="md-banner">{{ 'showtime.banner' | t }}</label>
              <input id="md-banner" name="bannerUrl" type="url" placeholder="https://" [(ngModel)]="bannerUrl" />
              <div class="preview banner">
                @switch (bannerKind()) {
                  @case ('video') { <video [src]="bannerUrl.trim()" [muted]="true" loop autoplay playsinline [attr.aria-label]="'showtime.banner' | t"></video> }
                  @case ('none') { <span class="muted small">{{ 'showtime.noMedia' | t }}</span> }
                  @default { <img [src]="bannerUrl.trim()" [alt]="('showtime.banner' | t) + ' · ' + s.movieTitle" /> }
                }
              </div>
            </div>
          </div>
          <button type="submit" [disabled]="busy()">{{ 'showtime.saveMedia' | t }}</button>
        </form>
        <form class="card movie" (ngSubmit)="saveMovie(s)">
          <h2>{{ 'movie.title' | t }}</h2>
          <p class="muted small">{{ 'movie.hint' | t }}</p>
          <div class="grid">
            <div class="field">
              <label for="mv-original">{{ 'movie.originalTitle' | t }}</label>
              <input id="mv-original" name="originalTitle" maxlength="160" [(ngModel)]="movie.originalTitle" />
            </div>
            <div class="field">
              <label for="mv-rating">{{ 'movie.ageRating' | t }}</label>
              <select id="mv-rating" name="ageRating" [(ngModel)]="movie.ageRating">
                <option value="">{{ 'movie.noRating' | t }}</option>
                @for (rating of ratings; track rating) { <option [value]="rating">{{ ('movie.rating.' + rating) | t }}</option> }
              </select>
            </div>
            <div class="field wide">
              <label for="mv-synopsis">{{ 'movie.synopsis' | t }}</label>
              <textarea id="mv-synopsis" name="synopsis" rows="5" maxlength="2000" [(ngModel)]="movie.synopsis"></textarea>
            </div>
            <div class="field">
              <label for="mv-genres">{{ 'movie.genres' | t }}</label>
              <textarea id="mv-genres" name="genres" rows="3" [(ngModel)]="movie.genres"></textarea>
            </div>
            <div class="field">
              <label for="mv-descriptors">{{ 'movie.contentDescriptors' | t }}</label>
              <textarea id="mv-descriptors" name="contentDescriptors" rows="3" [(ngModel)]="movie.contentDescriptors"></textarea>
            </div>
            <div class="field">
              <label for="mv-director">{{ 'movie.director' | t }}</label>
              <input id="mv-director" name="director" maxlength="160" [(ngModel)]="movie.director" />
            </div>
            <div class="field">
              <label for="mv-cast">{{ 'movie.cast' | t }}</label>
              <textarea id="mv-cast" name="cast" rows="3" [(ngModel)]="movie.cast"></textarea>
            </div>
            <div class="field">
              <label for="mv-country">{{ 'movie.country' | t }}</label>
              <input id="mv-country" name="country" maxlength="60" [(ngModel)]="movie.country" />
            </div>
            <div class="field">
              <label for="mv-year">{{ 'movie.releaseYear' | t }}</label>
              <input id="mv-year" name="releaseYear" inputmode="numeric" maxlength="4" [(ngModel)]="movie.releaseYear" />
            </div>
            <div class="field">
              <label for="mv-distributor">{{ 'movie.distributor' | t }}</label>
              <input id="mv-distributor" name="distributor" maxlength="80" [(ngModel)]="movie.distributor" />
            </div>
            <div class="field">
              <label for="mv-trailer">{{ 'movie.trailerUrl' | t }}</label>
              <input id="mv-trailer" name="trailerUrl" type="url" placeholder="https://" maxlength="500" [(ngModel)]="movie.trailerUrl" />
            </div>
          </div>
          <p class="muted small">{{ 'movie.listsHint' | t }}</p>
          <button type="submit" [disabled]="busy()">{{ 'movie.save' | t }}</button>
        </form>
        <div class="card table-wrap">
          <h2>{{ 'showtime.reservationsTitle' | t }}</h2>
          @if (reservations().length === 0) { <p class="muted">{{ 'showtime.noReservations' | t }}</p> }
          @else {
            <table>
              <thead><tr><th>{{ 'showtime.code' | t }}</th><th>{{ 'common.seats' | t }}</th><th>{{ 'common.status' | t }}</th>
                <th>{{ 'common.deadline' | t }}</th><th>{{ 'nav.charges' | t }}</th><th>{{ 'common.createdAt' | t }}</th><th></th></tr></thead>
              <tbody>
                @for (r of reservations(); track r.code) {
                  <tr>
                    <td class="mono">{{ r.code }}</td><td>{{ r.seats.join(', ') }}</td>
                    <td><span class="badge" [class]="r.status">{{ 'status.' + r.status | t }}</span></td>
                    <td>{{ r.expiresAt | time }}</td>
                    <td>@if (r.charge; as c) { {{ 'method.' + c.method | t }} · <span class="badge" [class]="c.status">{{ 'status.' + c.status | t }}</span> } @else { {{ 'common.none' | t }} }</td>
                    <td>{{ r.createdAt | dateTime }}</td>
                    <td>@if (r.status === 'RESERVED') {
                      <button type="button" class="small secondary" [disabled]="busy()" (click)="release(r)">{{ 'showtime.release' | t }}</button> }</td>
                  </tr>
                }
              </tbody>
            </table>
          }
        </div>
      } @else if (!error()) { <p class="muted">{{ 'common.loading' | t }}</p> }
    </section>`,
  styles: `
    .screen { margin: 1rem auto .75rem; max-width: 520px; text-align: center; font-size: .75rem; letter-spacing: .3em; text-transform: uppercase; color: var(--muted); border-top: 4px solid var(--primary); border-radius: 50% 50% 0 0 / 12px 12px 0 0; padding-top: .35rem; }
    .map { overflow-x: auto; padding-bottom: .5rem; }
    .seat-row { display: flex; gap: .3rem; align-items: center; justify-content: center; margin-bottom: .3rem; min-width: max-content; }
    .row-label { width: 1.5rem; text-align: center; font-weight: 600; color: var(--muted); }
    .seat { min-height: 34px; width: 42px; padding: 0; font-size: .72rem; border-radius: 6px 6px 3px 3px; background: var(--primary-soft); color: var(--primary-dark); border: 1px solid #A9D8D2; }
    .seat:hover:not(:disabled) { background: #CBEAE6; }
    .seat.selected { background: var(--accent); color: #fff; border-color: var(--accent); }
    .seat.RESERVED { background: var(--accent-soft); color: #9A3D06; border-color: #FBC9A2; }
    .seat.SOLD { background: #D9DDE1; color: #7B8794; border-color: #C4C9CF; }
    .seat.companion { border-style: dashed; }
    .seat:disabled { opacity: 1; cursor: default; }
    .legend { display: flex; gap: 1rem; flex-wrap: wrap; margin: .5rem 0 1rem; }
    .dot { display: inline-block; width: .8rem; height: .8rem; border-radius: 3px; margin-right: .3rem; vertical-align: -1px; background: var(--primary-soft); border: 1px solid #A9D8D2; }
    .dot.selected { background: var(--accent); } .dot.RESERVED { background: var(--accent-soft); } .dot.SOLD { background: #D9DDE1; }
    .media { display: grid; grid-template-columns: minmax(160px, 1fr) minmax(240px, 2.4fr); gap: 1rem; margin-bottom: 1rem; }
    @media (max-width: 640px) { .media { grid-template-columns: 1fr; } }
    .movie .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 0.75rem 1rem; }
    .movie .wide { grid-column: 1 / -1; }
    .movie textarea { width: 100%; resize: vertical; font: inherit; }
    .preview { margin-top: .5rem; border: 1px dashed var(--border); border-radius: 8px; overflow: hidden; display: flex; align-items: center; justify-content: center; background: var(--bg, #f4f6f8); }
    .preview.poster { aspect-ratio: 2 / 3; max-width: 220px; }
    .preview.banner { aspect-ratio: 16 / 9; }
    .preview img, .preview video { width: 100%; height: 100%; object-fit: cover; display: block; }`,
})
export class ShowtimeDetailPage implements OnInit {
  readonly id = input.required<string>();
  protected readonly showtime = signal<ShowtimeDetail | null>(null);
  protected readonly reservations = signal<BackOfficeReservation[]>([]);
  protected readonly selected = signal<string[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly rows = computed(() => seatRows(this.showtime()?.seats ?? []));
  protected readonly counts = computed(() => countByStatus(this.showtime()?.seats ?? []));
  protected posterUrl = '';
  protected bannerUrl = '';
  protected movie: MovieForm = movieForm(null);
  protected readonly ratings = AGE_RATINGS;
  private readonly api = inject(PartnerApi);
  private readonly i18n = inject(I18n);
  private mediaSaved = false;

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const id = Number(this.id());
    this.api.showtime(id).subscribe({
      next: showtime => {
        if (this.showtime()?.id !== showtime.id || this.mediaSaved) {
          this.posterUrl = showtime.posterUrl ?? '';
          this.bannerUrl = showtime.bannerUrl ?? '';
          this.movie = movieForm(showtime.movie);
          this.mediaSaved = false;
        }
        this.showtime.set(showtime);
        const free = new Set(showtime.seats.filter(seat => seat.status === 'AVAILABLE').map(seat => seat.code));
        this.selected.update(list => list.filter(code => free.has(code)));
      },
      error: error => this.error.set(errorMessage(this.i18n, error)),
    });
    this.api.reservations(id).subscribe({
      next: list => this.reservations.set(list),
      error: error => this.error.set(errorMessage(this.i18n, error)),
    });
  }

  protected bannerKind(): 'image' | 'animation' | 'video' | 'none' {
    return mediaKind(this.bannerUrl);
  }

  protected saveMedia(showtime: ShowtimeDetail): void {
    const media = { posterUrl: this.posterUrl.trim() || null, bannerUrl: this.bannerUrl.trim() || null };
    this.run(this.api.updateMedia(showtime.id, media), 'showtime.mediaSaved', () => (this.mediaSaved = true));
  }

  protected saveMovie(showtime: ShowtimeDetail): void {
    this.run(this.api.updateMovie(showtime.id, movieDetails(this.movie)), 'movie.saved', () => (this.mediaSaved = true));
  }

  protected isSelected(seat: Seat): boolean {
    return this.selected().includes(seat.code);
  }

  protected seatLabel(seat: Seat): string {
    const kind = seat.kind === 'STANDARD' ? '' : ` (${this.i18n.t('seat.' + seat.kind)})`;
    const state = this.isSelected(seat) ? this.i18n.t('seat.selected') : this.i18n.t('seat.' + seat.status);
    return `${seat.code}${kind}, ${state}`;
  }

  protected toggle(seat: Seat): void {
    this.selected.update(list => list.includes(seat.code) ? list.filter(code => code !== seat.code) : [...list, seat.code]);
  }

  protected sell(showtime: ShowtimeDetail): void {
    this.run(this.api.sellAtBoxOffice(showtime.id, this.selected()), 'showtime.sold.done', () => this.selected.set([]));
  }

  protected release(reservation: BackOfficeReservation): void {
    this.run(this.api.releaseAtBoxOffice(reservation.code), 'showtime.released');
  }

  protected cancel(showtime: ShowtimeDetail): void {
    if (!confirm(this.i18n.t('showtime.cancelConfirm', { id: showtime.id }))) {
      return;
    }
    this.run(this.api.cancelShowtime(showtime.id), 'showtime.canceled');
  }

  private run(action: Observable<unknown>, done: string, after?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.message.set(null);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.message.set(this.i18n.t(done));
        after?.();
        this.load();
      },
      error: error => {
        this.busy.set(false);
        this.error.set(errorMessage(this.i18n, error));
        this.load();
      },
    });
  }
}
