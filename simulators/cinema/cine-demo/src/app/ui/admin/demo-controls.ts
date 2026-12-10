import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, FormsModule, ReactiveFormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { errorMessage } from '../../api/api-error';
import { PartnerApi } from '../../api/partner-api';
import { I18n, TPipe } from '../../i18n/i18n';
import { DemoSettings, FAULT_OPERATIONS, Fault, FaultMode, FaultOperation } from '../../models';

/** Demo controls of the simulator: faults on the platform calls, reservation hold time and expire now. */
@Component({
  selector: 'app-demo-controls',
  imports: [ReactiveFormsModule, FormsModule, TPipe],
  template: `
    <section class="page">
      <h1>{{ 'demo.title' | t }}</h1>
      <p class="lead">{{ 'demo.lead' | t }}</p>
      @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
      @if (message()) { <div class="alert success" role="status">{{ message() }}</div> }
      <div class="card">
        <div class="row"><h2>{{ 'demo.faultsTitle' | t }}</h2><span class="spacer"></span>
          @if (faults().length) { <button type="button" class="small danger" [disabled]="busy()" (click)="clearAll()">{{ 'demo.clearFaults' | t }}</button> }</div>
        @if (faults().length === 0) { <p class="muted">{{ 'demo.noFaults' | t }}</p> }
        @else {
          <div class="table-wrap"><table>
            <thead><tr><th>{{ 'demo.operation' | t }}</th><th>{{ 'demo.mode' | t }}</th><th>{{ 'demo.delayMs' | t }}</th>
              <th>{{ 'demo.httpStatus' | t }}</th><th>{{ 'demo.remaining' | t }}</th><th></th></tr></thead>
            <tbody>
              @for (f of faults(); track f.operation) {
                <tr><td>{{ f.operation }}</td><td>{{ 'demo.mode.' + f.mode | t }}</td><td>{{ f.delayMs ?? '' }}</td>
                  <td>{{ f.status ?? '' }}</td><td>{{ f.times ?? '∞' }}</td>
                  <td><button type="button" class="small secondary" [disabled]="busy()" (click)="remove(f.operation)">{{ 'demo.removeFault' | t }}</button></td></tr>
              }
            </tbody>
          </table></div>
        }
        <form [formGroup]="faultForm" (ngSubmit)="addFault()" style="margin-top: 1rem">
          <div class="fields">
            <div class="field"><label for="f-op">{{ 'demo.operation' | t }}</label>
              <select id="f-op" formControlName="operation">@for (o of operations; track o) { <option [value]="o">{{ o }}</option> }</select></div>
            <div class="field"><label for="f-mode">{{ 'demo.mode' | t }}</label>
              <select id="f-mode" formControlName="mode">@for (m of modes; track m) { <option [value]="m">{{ 'demo.mode.' + m | t }}</option> }</select></div>
            @if (faultForm.controls.mode.value === 'DELAY') {
              <div class="field"><label for="f-delay">{{ 'demo.delayMs' | t }}</label><input id="f-delay" type="number" min="1" formControlName="delayMs" /></div>
            }
            @if (faultForm.controls.mode.value === 'ERROR') {
              <div class="field"><label for="f-status">{{ 'demo.httpStatus' | t }}</label><input id="f-status" type="number" min="400" max="599" formControlName="status" /></div>
            }
            <div class="field"><label for="f-times">{{ 'demo.times' | t }}</label><input id="f-times" type="number" min="1" formControlName="times" /></div>
          </div>
          <button type="submit" class="accent" [disabled]="busy()">{{ 'demo.addFault' | t }}</button>
        </form>
      </div>
      <div class="grid">
        <form class="card" (ngSubmit)="saveHold()">
          <h2>{{ 'demo.holdTitle' | t }}</h2>
          <div class="field"><label for="hold">{{ 'demo.holdSeconds' | t }}</label>
            <input id="hold" name="hold" type="number" min="1" [(ngModel)]="holdSeconds" /></div>
          @if (settings(); as s) { <p class="muted small">{{ 'demo.holdEffective' | t: { seconds: s.effectiveHoldSeconds } }}</p> }
          <button type="submit" [disabled]="busy()">{{ 'common.save' | t }}</button>
        </form>
        <div class="card">
          <h2>{{ 'demo.expireTitle' | t }}</h2>
          <p class="muted small">{{ 'demo.expireHint' | t }}</p>
          <button type="button" class="accent" [disabled]="busy()" (click)="expireNow()">{{ 'demo.expireNow' | t }}</button>
        </div>
      </div>
    </section>`,
})
export class DemoControls implements OnInit {
  protected readonly operations = FAULT_OPERATIONS;
  protected readonly modes: FaultMode[] = ['DELAY', 'ERROR', 'REJECT'];
  protected readonly faults = signal<Fault[]>([]);
  protected readonly settings = signal<DemoSettings | null>(null);
  protected holdSeconds: number | null = null;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly faultForm = new FormGroup({
    operation: new FormControl<FaultOperation>('RESERVE', { nonNullable: true }),
    mode: new FormControl<FaultMode>('ERROR', { nonNullable: true }),
    delayMs: new FormControl<number | null>(3000),
    status: new FormControl<number | null>(503),
    times: new FormControl<number | null>(1),
  });
  private readonly api = inject(PartnerApi);
  private readonly i18n = inject(I18n);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.api.faults().subscribe({ next: list => this.faults.set(list), error: error => this.fail(error) });
    this.api.settings().subscribe({
      next: settings => {
        this.settings.set(settings);
        this.holdSeconds = settings.holdSeconds ?? null;
      },
      error: error => this.fail(error),
    });
  }

  protected addFault(): void {
    const v = this.faultForm.getRawValue();
    const fault: Fault = {
      operation: v.operation,
      mode: v.mode,
      delayMs: v.mode === 'DELAY' ? v.delayMs ?? undefined : undefined,
      status: v.mode === 'ERROR' ? v.status ?? undefined : undefined,
      times: v.times ?? undefined,
    };
    this.run(this.api.putFault(fault));
  }

  protected remove(operation: FaultOperation): void {
    this.run(this.api.clearFault(operation));
  }

  protected clearAll(): void {
    this.run(this.api.clearFaults());
  }

  protected saveHold(): void {
    this.run(this.api.saveSettings(this.holdSeconds || null));
  }

  protected expireNow(): void {
    this.run(this.api.expireNow(), result => this.i18n.t('demo.expired', { count: (result as { expired: number }).expired }));
  }

  private run(action: Observable<unknown>, done?: (result: unknown) => string): void {
    this.busy.set(true);
    this.error.set(null);
    this.message.set(null);
    action.subscribe({
      next: result => {
        this.busy.set(false);
        if (done) {
          this.message.set(done(result));
        }
        this.load();
      },
      error: error => {
        this.busy.set(false);
        this.fail(error);
      },
    });
  }

  private fail(error: unknown): void {
    this.error.set(errorMessage(this.i18n, error));
  }
}
