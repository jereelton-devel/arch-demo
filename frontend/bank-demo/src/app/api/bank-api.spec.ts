import { HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { environment } from '../../environments/environment';
import { entry } from '../testing/fixtures';
import { BankApi } from './bank-api';
import { sessionGuard, sessionInterceptor } from './session';
import { SessionStore } from './session-store';

describe('BankApi and the session', () => {
  const base = environment.bankApiUrl;
  let api: BankApi;
  let http: HttpTestingController;
  let store: SessionStore;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([sessionInterceptor])), provideHttpClientTesting()],
    });
    api = TestBed.inject(BankApi);
    http = TestBed.inject(HttpTestingController);
    store = TestBed.inject(SessionStore);
  });

  afterEach(() => http.verify());

  it('logs in without a token and then sends the token of the session', () => {
    api.login(' 0001 ', '12345-6', '123456').subscribe(session => store.start(session));
    const login = http.expectOne(`${base}/sessions`);
    expect(login.request.body).toEqual({ branch: '0001', account: '12345-6', password: '123456' });
    expect(login.request.headers.has('Authorization')).toBe(false);
    login.flush({ token: 't-1', expiresAt: '2999-01-01T00:00:00', holderName: 'Maria Silva' });
    expect(store.loggedIn()).toBe(true);

    api.account().subscribe();
    expect(http.expectOne(`${base}/accounts/me`).request.headers.get('Authorization')).toBe('Bearer t-1');
    expect(JSON.parse(sessionStorage.getItem('bank-demo.session')!).token).toBe('t-1');
  });

  it('an expired session is not used', () => {
    store.start({ token: 't-old', expiresAt: '2000-01-01T00:00:00', holderName: 'Maria Silva' });
    expect(store.loggedIn()).toBe(false);
    api.account().subscribe({ error: () => undefined });
    expect(http.expectOne(`${base}/accounts/me`).request.headers.has('Authorization')).toBe(false);
  });

  it('the bank ending the session goes back to the login', () => {
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    store.start({ token: 't-1', expiresAt: '2999-01-01T00:00:00', holderName: 'Maria Silva' });
    let error: HttpErrorResponse | undefined;
    api.account().subscribe({ error: e => (error = e) });
    http.expectOne(`${base}/accounts/me`).flush({ errorCode: 14003, message: 'x' }, { status: 401, statusText: 'Unauthorized' });
    expect(error!.status).toBe(401);
    expect(store.loggedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { expired: 1 } });
  });

  it('statement with the total of the header, deposit, preview and the payment with its key', () => {
    store.start({ token: 't-1', expiresAt: '2999-01-01T00:00:00', holderName: 'Maria Silva' });
    let total = 0;
    api.statement(1, 10).subscribe(page => (total = page.total));
    const statement = http.expectOne(r => r.url === `${base}/accounts/me/statement`);
    expect(statement.request.params.get('page')).toBe('1');
    expect(statement.request.params.get('size')).toBe('10');
    statement.flush([entry()], { headers: { 'X-Total-Count': '11' } });
    expect(total).toBe(11);

    api.deposit(100).subscribe();
    expect(http.expectOne(`${base}/accounts/me/deposits`).request.body).toEqual({ amount: 100 });

    api.preview(' PIX|c|1.00 ').subscribe();
    expect(http.expectOne(`${base}/pix/preview`).request.body).toEqual({ pixCode: 'PIX|c|1.00' });

    api.pay(' PIX|c|1.00 ', '123456', 'k-1').subscribe();
    const pay = http.expectOne(`${base}/pix/payments`);
    expect(pay.request.body).toEqual({ pixCode: 'PIX|c|1.00', password: '123456' });
    expect(pay.request.headers.get('Idempotency-Key')).toBe('k-1');

    api.logout().subscribe();
    expect(http.expectOne(`${base}/sessions`).request.method).toBe('DELETE');
  });

  it('card routes: read, issue and block with the password (spec 043)', () => {
    api.card().subscribe();
    expect(http.expectOne(`${base}/cards/me`).request.method).toBe('GET');
    api.issueCard('123456').subscribe();
    const issue = http.expectOne(`${base}/cards/me`);
    expect(issue.request.method).toBe('POST');
    expect(issue.request.body).toEqual({ password: '123456' });
    api.blockCard('123456', true).subscribe();
    expect(http.expectOne(`${base}/cards/me/block`).request.body).toEqual({ password: '123456' });
    api.blockCard('123456', false).subscribe();
    expect(http.expectOne(`${base}/cards/me/unblock`).request.method).toBe('POST');
  });

  it('the pages of the account need a session', () => {
    const run = () => TestBed.runInInjectionContext(() => sessionGuard({} as never, {} as never));
    expect(String(run())).toBe('/login');
    store.start({ token: 't-1', expiresAt: '2999-01-01T00:00:00', holderName: 'Maria Silva' });
    expect(run()).toBe(true);
  });
});
