import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { I18n } from '../i18n/i18n';
import { checkoutCharge } from '../testing/fixtures';
import { errorMessage } from './api-error';
import { CheckoutApi } from './checkout-api';

describe('CheckoutApi', () => {
  const base = `${environment.simulatorBaseUrl}/checkout`;
  let api: CheckoutApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(CheckoutApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reads the charge without the API key', () => {
    let result: unknown;
    api.charge('c-1').subscribe(charge => (result = charge));
    const request = http.expectOne(`${base}/charges/c-1`);
    expect(request.request.method).toBe('GET');
    expect(request.request.headers.has('X-Api-Key')).toBe(false);
    request.flush(checkoutCharge());
    expect(result).toEqual(checkoutCharge({ expiresAt: (result as { expiresAt: string }).expiresAt }));
  });

  it('sends the card payment (the PIX is paid in the bank of the customer, spec 042)', () => {
    const card = { holder: 'MARIA', number: '4111 1111 1111 1111', expiry: '12/30', cvv: '123' };
    api.payWithCard('c-1', card).subscribe();
    const cardRequest = http.expectOne(`${base}/charges/c-1/card-payments`);
    expect(cardRequest.request.body).toEqual(card);
    cardRequest.flush(checkoutCharge({ status: 'PAID' }));
  });

  it('sends the debit payment to its own route (spec 043)', () => {
    const card = { holder: 'MARIA', number: '5067 9912 3456 7898', expiry: '12/31', cvv: '123' };
    api.payWithDebit('c-1', card).subscribe();
    const request = http.expectOne(`${base}/charges/c-1/debit-payments`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(card);
    request.flush(checkoutCharge({ method: 'DEBIT_CARD', status: 'PAID' }));
  });

  it('turns the error code into the message of the screen', () => {
    const i18n = TestBed.inject(I18n);
    let message = '';
    api.charge('nope').subscribe({ error: error => (message = errorMessage(i18n, error)) });
    http.expectOne(`${base}/charges/nope`).flush({ errorCode: 9013, message: 'Charge not found' },
      { status: 404, statusText: 'Not Found' });
    expect(message).toBe('Cobrança não encontrada.');

    api.charge('down').subscribe({ error: error => (message = errorMessage(i18n, error)) });
    http.expectOne(`${base}/charges/down`).error(new ProgressEvent('error'), { status: 0 });
    expect(message).toContain('não respondeu');
  });
});
