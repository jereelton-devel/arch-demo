import { Pipe, PipeTransform } from '@angular/core';
import { formatDateTime, formatMoney } from '../domain/format';

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(value: number | null | undefined): string {
    return formatMoney(value);
  }
}

/** LocalDateTime of the bank (UTC) in the local time of the browser. */
@Pipe({ name: 'dateTime' })
export class DateTimePipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return formatDateTime(value);
  }
}
