import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { environment } from '../../environments/environment';
import { ApiKeyStore, apiKeyInterceptor } from './api-key';
import { PartnerApi } from './partner-api';

describe('apiKeyInterceptor', () => {
  let http: HttpTestingController;
  let store: ApiKeyStore;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiKeyInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    store = TestBed.inject(ApiKeyStore);
  });

  afterEach(() => http.verify());

  it('adds the key and X-Back-Office to the simulator API only', () => {
    store.set(' key-1 ');
    TestBed.inject(PartnerApi).showtimes().subscribe();
    const api = http.expectOne(`${environment.simulatorBaseUrl}/api/showtimes`);
    expect(api.request.headers.get('X-Api-Key')).toBe('key-1');
    expect(api.request.headers.get('X-Back-Office')).toBe('true');
    api.flush([]);

    TestBed.inject(HttpClient).get(`${environment.simulatorBaseUrl}/checkout/charges/c-1`).subscribe();
    const checkout = http.expectOne(`${environment.simulatorBaseUrl}/checkout/charges/c-1`);
    expect(checkout.request.headers.has('X-Api-Key')).toBe(false);
    checkout.flush({});
  });

  it('forgets a refused key and goes back to the access screen', () => {
    store.set('wrong');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.inject(PartnerApi).charges().subscribe({ error: () => undefined });
    http.expectOne(r => r.url === `${environment.simulatorBaseUrl}/api/demo/charges`)
      .flush({ errorCode: 9005 }, { status: 401, statusText: 'Unauthorized' });
    expect(store.get()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/admin/login'], expect.anything());
  });

  it('sends the demo charge actions', () => {
    store.set('key-1');
    const api = TestBed.inject(PartnerApi);
    api.payCharge('c-1', true, false, true).subscribe();
    const pay = http.expectOne(`${environment.simulatorBaseUrl}/api/demo/charges/c-1/pay`);
    expect(pay.request.body).toEqual({ outcome: 'APPROVED', issueInvoice: false, late: true });
    pay.flush({});
    api.charges('PAID', 10).subscribe();
    const list = http.expectOne(r => r.url === `${environment.simulatorBaseUrl}/api/demo/charges`);
    expect(list.request.params.get('status')).toBe('PAID');
    expect(list.request.params.get('limit')).toBe('10');
    list.flush([]);
  });
});
