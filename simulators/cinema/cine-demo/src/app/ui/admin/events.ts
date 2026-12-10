import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { errorMessage } from '../../api/api-error';
import { PartnerApi } from '../../api/partner-api';
import { I18n, TPipe } from '../../i18n/i18n';
import { EVENT_TYPES, EventDelivery, NewEvent, PartnerEvent, PartnerEventType } from '../../models';
import { DateTimePipe } from '../pipes';

/** Events sent to the platform (webhook): recent ones, replay (same eventId) and a perturbed event sent once. */
@Component({
  selector: 'app-events',
  imports: [ReactiveFormsModule, TPipe, DateTimePipe],
  template: `
    <section class="page">
      <div class="row"><h1>{{ 'events.title' | t }}</h1><span class="spacer"></span>
        <button type="button" class="small secondary" (click)="load()">{{ 'common.refresh' | t }}</button></div>
      @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
      @if (delivery(); as d) {
        <div class="alert" [class.success]="d.delivered" [class.warn]="!d.delivered" role="status">
          {{ d.event.type }} · {{ 'events.result' | t: { status: d.platformStatus, delivered: (d.delivered ? 'events.delivered' : 'events.notDelivered') | t } }}
        </div>
      }
      <div class="card table-wrap">
        @if (events().length === 0) { <p class="muted">{{ 'events.empty' | t }}</p> }
        @else {
          <table>
            <thead><tr><th>{{ 'events.when' | t }}</th><th>{{ 'events.type' | t }}</th><th>{{ 'common.session' | t }}</th>
              <th>{{ 'events.reservation' | t }}</th><th>{{ 'common.seats' | t }}</th><th>{{ 'common.invoice' | t }}</th><th></th></tr></thead>
            <tbody>
              @for (e of events(); track e.eventId) {
                <tr>
                  <td>{{ e.occurredAt | dateTime }}</td><td><span class="badge">{{ e.type }}</span></td><td>{{ e.showtimeId }}</td>
                  <td class="mono">{{ e.reservationCode ?? ('common.none' | t) }}</td><td>{{ e.seats?.join(', ') ?? '' }}</td>
                  <td>{{ e.charge?.invoiceNumber ?? '' }}</td>
                  <td><button type="button" class="small secondary" [disabled]="busy()" (click)="replay(e)">{{ 'events.replay' | t }}</button></td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>
      <form class="card" [formGroup]="form" (ngSubmit)="send()">
        <h2>{{ 'events.sendTitle' | t }}</h2>
        <p class="muted small">{{ 'events.sendHint' | t }}</p>
        <div class="fields">
          <div class="field"><label for="ev-type">{{ 'events.type' | t }}</label>
            <select id="ev-type" formControlName="type">@for (t of types; track t) { <option [value]="t">{{ t }}</option> }</select></div>
          <div class="field"><label for="ev-showtime">{{ 'events.showtimeId' | t }}</label><input id="ev-showtime" type="number" formControlName="showtimeId" /></div>
          <div class="field"><label for="ev-reservation">{{ 'events.reservation' | t }}</label><input id="ev-reservation" formControlName="reservationCode" /></div>
          <div class="field"><label for="ev-seats">{{ 'events.seats' | t }}</label><input id="ev-seats" formControlName="seats" /></div>
          <div class="field"><label for="ev-occurred">{{ 'events.occurredAt' | t }}</label><input id="ev-occurred" formControlName="occurredAt" placeholder="2026-01-01T00:00:00Z" /></div>
          <div class="field"><label for="ev-skew">{{ 'events.skew' | t }}</label><input id="ev-skew" type="number" formControlName="timestampSkewSeconds" /></div>
        </div>
        <label class="check field"><input type="checkbox" formControlName="validSignature" />{{ 'events.validSignature' | t }}</label>
        <button type="submit" [disabled]="busy() || !form.controls.showtimeId.value">{{ 'events.send' | t }}</button>
      </form>
    </section>`,
})
export class Events implements OnInit {
  protected readonly types = EVENT_TYPES;
  protected readonly events = signal<PartnerEvent[]>([]);
  protected readonly delivery = signal<EventDelivery | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = new FormGroup({
    type: new FormControl<PartnerEventType>('SEATS_CHANGED', { nonNullable: true }),
    showtimeId: new FormControl<number | null>(null),
    reservationCode: new FormControl('', { nonNullable: true }),
    seats: new FormControl('', { nonNullable: true }),
    occurredAt: new FormControl('', { nonNullable: true }),
    timestampSkewSeconds: new FormControl<number | null>(null),
    validSignature: new FormControl(true, { nonNullable: true }),
  });
  private readonly api = inject(PartnerApi);
  private readonly i18n = inject(I18n);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.api.events().subscribe({
      next: list => {
        this.events.set(list);
        this.error.set(null);
      },
      error: error => this.error.set(errorMessage(this.i18n, error)),
    });
  }

  protected replay(event: PartnerEvent): void {
    this.deliver(this.api.replayEvent(event.eventId));
  }

  protected send(): void {
    const v = this.form.getRawValue();
    const seats = v.seats.split(',').map(seat => seat.trim().toUpperCase()).filter(Boolean);
    const event: NewEvent = {
      type: v.type,
      showtimeId: Number(v.showtimeId),
      reservationCode: v.reservationCode.trim() || undefined,
      seats: seats.length ? seats : undefined,
      occurredAt: v.occurredAt.trim() || undefined,
      validSignature: v.validSignature,
      timestampSkewSeconds: v.timestampSkewSeconds ?? undefined,
    };
    this.deliver(this.api.sendEvent(event));
  }

  private deliver(action: Observable<EventDelivery>): void {
    this.busy.set(true);
    this.error.set(null);
    this.delivery.set(null);
    action.subscribe({
      next: delivery => {
        this.busy.set(false);
        this.delivery.set(delivery);
        this.load();
      },
      error: error => {
        this.busy.set(false);
        this.error.set(errorMessage(this.i18n, error));
      },
    });
  }
}
