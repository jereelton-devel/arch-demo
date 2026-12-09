import { Component, input } from '@angular/core';
import { TPipe } from '../i18n/i18n';
import { Entry } from '../models';
import { DateTimePipe, MoneyPipe } from './pipes';

/** Lines of the statement: money out in red, money in in green. */
@Component({
  selector: 'app-entry-list',
  imports: [TPipe, MoneyPipe, DateTimePipe],
  template: `
    <ul class="entries">
      @for (entry of entries(); track entry.id) {
        <li class="entry" data-testid="entry">
          <div>
            <div class="entry-title">{{ ('kind.' + entry.kind) | t }}{{ entry.counterparty ? ' · ' + entry.counterparty : '' }}</div>
            <div class="muted small">
              {{ entry.createdAt | dateTime }}
              @if (entry.description) { · {{ entry.description }} }
              @if (entry.returnReason) { · {{ ('reason.' + entry.returnReason) | t }} }
            </div>
          </div>
          <div class="entry-amount">
            <div [class]="entry.kind === 'PIX_OUT' ? 'out' : 'in'">{{ entry.kind === 'PIX_OUT' ? '−' : '+' }} {{ entry.amount | money }}</div>
            <span class="badge" [class]="'badge ' + entry.status">{{ ('status.' + entry.status) | t }}</span>
          </div>
        </li>
      }
    </ul>`,
})
export class EntryList {
  readonly entries = input.required<Entry[]>();
}
