import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../../api/api-error';
import { PartnerApi } from '../../api/partner-api';
import { localInputToUtc } from '../../domain/format';
import { I18n, TPipe } from '../../i18n/i18n';
import { NewShowtime, Showtime } from '../../models';
import { DateTimePipe, MoneyPipe } from '../pipes';

/** Showtimes of the cinema and the demo control that creates a fresh one. */
@Component({
  selector: 'app-showtimes',
  imports: [ReactiveFormsModule, RouterLink, TPipe, MoneyPipe, DateTimePipe],
  template: `
    <section class="page">
      <div class="row"><h1>{{ 'showtimes.title' | t }}</h1><span class="spacer"></span>
        <button type="button" class="small secondary" (click)="load()">{{ 'common.refresh' | t }}</button></div>
      @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
      <div class="card table-wrap">
        @if (showtimes().length === 0) { <p class="muted">{{ loading() ? ('common.loading' | t) : ('showtimes.empty' | t) }}</p> }
        @else {
          <table>
            <thead><tr><th>#</th><th>{{ 'common.movie' | t }}</th><th>{{ 'common.room' | t }}</th>
              <th>{{ 'showtimes.startsAt' | t }}</th><th>{{ 'showtimes.price' | t }}</th><th>{{ 'common.status' | t }}</th><th></th></tr></thead>
            <tbody>
              @for (s of showtimes(); track s.id) {
                <tr>
                  <td>{{ s.id }}</td><td>{{ s.movieTitle }}</td><td>{{ s.room }}</td><td>{{ s.startsAt | dateTime }}</td>
                  <td>{{ s.price | money }}</td><td><span class="badge" [class]="s.status">{{ 'status.' + s.status | t }}</span></td>
                  <td><a class="button small secondary" [routerLink]="['/admin/showtimes', s.id]">{{ 'showtimes.open' | t }}</a></td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>
      <form class="card" [formGroup]="form" (ngSubmit)="create()">
        <h2>{{ 'showtimes.newTitle' | t }}</h2>
        <p class="muted small">{{ 'showtimes.newHint' | t }}</p>
        <div class="fields">
          <div class="field"><label for="st-movie">{{ 'common.movie' | t }}</label><input id="st-movie" formControlName="movieTitle" /></div>
          <div class="field"><label for="st-room">{{ 'common.room' | t }}</label><input id="st-room" formControlName="room" /></div>
          <div class="field"><label for="st-start">{{ 'showtimes.startsAt' | t }}</label><input id="st-start" type="datetime-local" formControlName="startsAt" /></div>
          <div class="field"><label for="st-duration">{{ 'showtimes.duration' | t }}</label><input id="st-duration" type="number" min="1" max="600" formControlName="durationMinutes" /></div>
          <div class="field"><label for="st-price">{{ 'showtimes.price' | t }}</label><input id="st-price" type="number" min="0" step="0.01" formControlName="price" /></div>
          <div class="field"><label for="st-rows">{{ 'showtimes.rows' | t }}</label><input id="st-rows" type="number" min="1" max="26" formControlName="rows" /></div>
          <div class="field"><label for="st-seats">{{ 'showtimes.seatsPerRow' | t }}</label><input id="st-seats" type="number" min="1" max="99" formControlName="seatsPerRow" /></div>
        </div>
        <p class="muted small">{{ 'showtimes.mediaHint' | t }}</p>
        <div class="fields">
          <div class="field"><label for="st-poster">{{ 'showtimes.posterUrl' | t }}</label><input id="st-poster" type="url" formControlName="posterUrl" placeholder="https://" /></div>
          <div class="field"><label for="st-banner">{{ 'showtimes.bannerUrl' | t }}</label><input id="st-banner" type="url" formControlName="bannerUrl" placeholder="https://" /></div>
        </div>
        @if (created()) { <div class="alert success">{{ created() }}</div> }
        @if (createError()) { <div class="alert error" role="alert">{{ createError() }}</div> }
        <button type="submit" [disabled]="busy()">{{ 'showtimes.create' | t }}</button>
      </form>
    </section>`,
})
export class Showtimes implements OnInit {
  protected readonly showtimes = signal<Showtime[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly created = signal<string | null>(null);
  protected readonly createError = signal<string | null>(null);
  protected readonly form = new FormGroup({
    movieTitle: new FormControl('', { nonNullable: true }),
    room: new FormControl('', { nonNullable: true }),
    startsAt: new FormControl('', { nonNullable: true }),
    durationMinutes: new FormControl<number | null>(null),
    price: new FormControl<number | null>(null),
    rows: new FormControl<number | null>(null),
    seatsPerRow: new FormControl<number | null>(null),
    posterUrl: new FormControl('', { nonNullable: true }),
    bannerUrl: new FormControl('', { nonNullable: true }),
  });
  private readonly api = inject(PartnerApi);
  private readonly i18n = inject(I18n);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.showtimes().subscribe({
      next: list => {
        this.loading.set(false);
        this.error.set(null);
        this.showtimes.set([...list].sort((a, b) => b.id - a.id));
      },
      error: error => {
        this.loading.set(false);
        this.error.set(errorMessage(this.i18n, error));
      },
    });
  }

  protected create(): void {
    const v = this.form.getRawValue();
    const request: NewShowtime = {
      movieTitle: v.movieTitle.trim() || undefined,
      room: v.room.trim() || undefined,
      startsAt: localInputToUtc(v.startsAt),
      durationMinutes: v.durationMinutes ?? undefined,
      price: v.price ?? undefined,
      rows: v.rows ?? undefined,
      seatsPerRow: v.seatsPerRow ?? undefined,
      posterUrl: v.posterUrl.trim() || undefined,
      bannerUrl: v.bannerUrl.trim() || undefined,
    };
    this.busy.set(true);
    this.created.set(null);
    this.createError.set(null);
    this.api.createShowtime(request).subscribe({
      next: showtime => {
        this.busy.set(false);
        this.created.set(this.i18n.t('showtimes.created', { id: showtime.id }));
        this.form.reset();
        this.load();
      },
      error: error => {
        this.busy.set(false);
        this.createError.set(errorMessage(this.i18n, error));
      },
    });
  }
}
