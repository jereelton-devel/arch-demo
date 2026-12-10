import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { CardPayment, CheckoutCharge } from '../models';

/**
 * Public checkout of the simulator (no X-Api-Key): the card checkout page. The PIX is paid in the bank of the customer
 * (BANK-SIMULATOR, spec 042), which reads the charge and tells the cinema by itself.
 */
@Injectable({ providedIn: 'root' })
export class CheckoutApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.simulatorBaseUrl}/checkout`;

  charge(chargeId: string): Observable<CheckoutCharge> {
    return this.http.get<CheckoutCharge>(`${this.base}/charges/${encodeURIComponent(chargeId)}`);
  }

  payWithCard(chargeId: string, card: CardPayment): Observable<CheckoutCharge> {
    return this.http.post<CheckoutCharge>(`${this.base}/charges/${encodeURIComponent(chargeId)}/card-payments`, card);
  }

  /** Debit card (spec 043): the cinema asks the bank of the card, which debits at once or declines with a reason. */
  payWithDebit(chargeId: string, card: CardPayment): Observable<CheckoutCharge> {
    return this.http.post<CheckoutCharge>(`${this.base}/charges/${encodeURIComponent(chargeId)}/debit-payments`, card);
  }
}
