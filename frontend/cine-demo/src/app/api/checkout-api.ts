import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { CardPayment, CheckoutCharge } from '../models';

/** Public checkout of the simulator (no X-Api-Key): card checkout page and PIX of the simulated bank app. */
@Injectable({ providedIn: 'root' })
export class CheckoutApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.simulatorBaseUrl}/checkout`;

  charge(chargeId: string): Observable<CheckoutCharge> {
    return this.http.get<CheckoutCharge>(`${this.base}/charges/${encodeURIComponent(chargeId)}`);
  }

  chargeOfPixCode(pixCode: string): Observable<CheckoutCharge> {
    return this.http.get<CheckoutCharge>(`${this.base}/pix`, { params: { code: pixCode.trim() } });
  }

  payWithCard(chargeId: string, card: CardPayment): Observable<CheckoutCharge> {
    return this.http.post<CheckoutCharge>(`${this.base}/charges/${encodeURIComponent(chargeId)}/card-payments`, card);
  }

  payWithPix(chargeId: string, pixCode: string, approved: boolean): Observable<CheckoutCharge> {
    return this.http.post<CheckoutCharge>(`${this.base}/charges/${encodeURIComponent(chargeId)}/pix-payments`,
      { pixCode: pixCode.trim(), outcome: approved ? 'APPROVED' : 'REFUSED' });
  }
}
