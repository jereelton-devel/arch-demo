import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { errorMessage } from '../../api/api-error';
import { PartnerApi } from '../../api/partner-api';
import { I18n, TPipe } from '../../i18n/i18n';
import { BackOfficeCharge, Charge, ChargeStatus } from '../../models';
import { DateTimePipe, MoneyPipe, TimePipe } from '../pipes';

/**
 * Charges of the cinema (spec 034): status, invoice and refund, and the demo actions on a charge (the customer pays
 * or is refused, late payment, invoice issued later).
 */
@Component({
  selector: 'app-charges',
  imports: [FormsModule, TPipe, MoneyPipe, DateTimePipe, TimePipe],
  template: `
    <section class="page">
      <div class="row">
        <h1>{{ 'charges.title' | t }}</h1><span class="spacer"></span>
        <label class="check"><input type="checkbox" [(ngModel)]="autoRefresh" (ngModelChange)="schedule()" />{{ 'common.autoRefresh' | t }}</label>
        <select [(ngModel)]="status" (ngModelChange)="load()" [attr.aria-label]="'charges.filter' | t" style="width: auto">
          <option value="">{{ 'charges.all' | t }}</option>
          @for (s of statuses; track s) { <option [value]="s">{{ 'status.' + s | t }}</option> }
        </select>
        <button type="button" class="small secondary" (click)="load()">{{ 'common.refresh' | t }}</button>
      </div>
      <p class="muted small">{{ 'charges.lateHint' | t }}</p>
      @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
      @if (message()) { <div class="alert success" role="status">{{ message() }}</div> }
      <div class="card table-wrap">
        @if (charges().length === 0) { <p class="muted">{{ 'charges.empty' | t }}</p> }
        @else {
          <table>
            <thead><tr><th>{{ 'common.createdAt' | t }}</th><th>{{ 'common.movie' | t }}</th><th>{{ 'common.seats' | t }}</th>
              <th>{{ 'common.method' | t }}</th><th>{{ 'common.amount' | t }}</th><th>{{ 'common.status' | t }}</th>
              <th>{{ 'common.deadline' | t }}</th><th>{{ 'common.invoice' | t }}</th><th>{{ 'common.actions' | t }}</th></tr></thead>
            <tbody>
              @for (c of charges(); track c.chargeId) {
                <tr>
                  <td>{{ c.createdAt | dateTime }}</td><td>{{ c.movieTitle }} <span class="muted small">#{{ c.showtimeId }}</span></td>
                  <td>{{ c.seats.join(', ') }}</td><td>{{ 'method.' + c.method | t }}</td><td>{{ c.amount | money }}</td>
                  <td><span class="badge" [class]="c.status">{{ 'status.' + c.status | t }}</span></td>
                  <td>{{ c.expiresAt | time }}</td>
                  <td>@if (c.invoiceNumber) { {{ c.invoiceCanceledAt ? ('charges.canceledInvoice' | t: { number: c.invoiceNumber }) : c.invoiceNumber }} } @else { {{ 'common.none' | t }} }</td>
                  <td class="actions">
                    @if (c.status === 'PENDING') {
                      <button type="button" class="small" [disabled]="busy()" (click)="pay(c, true, true)">{{ 'charges.approve' | t }}</button>
                      <button type="button" class="small secondary" [disabled]="busy()" (click)="pay(c, true, false)">{{ 'charges.approveNoInvoice' | t }}</button>
                      <button type="button" class="small danger" [disabled]="busy()" (click)="pay(c, false, false)">{{ 'charges.refuse' | t }}</button>
                      @if (c.checkoutUrl) { <a class="button small secondary" [href]="c.checkoutUrl" target="_blank" rel="noopener">{{ 'charges.checkout' | t }}</a> }
                    }
                    @if (c.status === 'PENDING' || c.status === 'EXPIRED') {
                      <button type="button" class="small secondary" [disabled]="busy()" (click)="pay(c, true, true, true)">{{ 'charges.approveLate' | t }}</button>
                    }
                    @if ((c.status === 'PAID' || c.status === 'REFUNDED') && !c.invoiceNumber) {
                      <button type="button" class="small" [disabled]="busy()" (click)="invoice(c)">{{ 'charges.issueInvoice' | t }}</button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>
    </section>`,
})
export class Charges implements OnInit {
  protected readonly statuses: ChargeStatus[] = ['PENDING', 'PAID', 'REFUSED', 'EXPIRED', 'REFUNDED'];
  protected status: ChargeStatus | '' = '';
  protected autoRefresh = true;
  protected readonly charges = signal<BackOfficeCharge[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  private timer?: ReturnType<typeof setInterval>;
  private readonly api = inject(PartnerApi);
  private readonly i18n = inject(I18n);

  constructor() {
    inject(DestroyRef).onDestroy(() => clearInterval(this.timer));
  }

  ngOnInit(): void {
    this.load();
    this.schedule();
  }

  load(): void {
    this.api.charges(this.status || undefined).subscribe({
      next: list => {
        this.charges.set(list);
        this.error.set(null);
      },
      error: error => this.error.set(errorMessage(this.i18n, error)),
    });
  }

  protected schedule(): void {
    clearInterval(this.timer);
    if (this.autoRefresh) {
      this.timer = setInterval(() => this.load(), 5000);
    }
  }

  protected pay(charge: BackOfficeCharge, approved: boolean, issueInvoice: boolean, late = false): void {
    this.run(this.api.payCharge(charge.chargeId, approved, issueInvoice, late));
  }

  protected invoice(charge: BackOfficeCharge): void {
    this.run(this.api.issueInvoice(charge.chargeId));
  }

  private run(action: Observable<Charge>): void {
    this.busy.set(true);
    this.message.set(null);
    this.error.set(null);
    action.subscribe({
      next: charge => {
        this.busy.set(false);
        this.message.set(this.i18n.t('charges.done', { status: this.i18n.t('status.' + charge.status).toLowerCase() }));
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
