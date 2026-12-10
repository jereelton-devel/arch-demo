import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { environment } from '../../environments/environment';
import { Account, Card, Entry, IssuedCard, PixPayment, PixPreview, Session, StatementPage } from '../models';

/** API of the simulated bank (BANK-SIMULATOR, spec 042). The token goes by the sessionInterceptor. */
@Injectable({ providedIn: 'root' })
export class BankApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.bankApiUrl;

  login(branch: string, account: string, password: string): Observable<Session> {
    return this.http.post<Session>(`${this.base}/sessions`, { branch: branch.trim(), account: account.trim(), password });
  }

  logout(): Observable<void> {
    return this.http.delete<void>(`${this.base}/sessions`);
  }

  account(): Observable<Account> {
    return this.http.get<Account>(`${this.base}/accounts/me`);
  }

  statement(page: number, size: number): Observable<StatementPage> {
    return this.http
      .get<Entry[]>(`${this.base}/accounts/me/statement`, { params: { page, size }, observe: 'response' })
      .pipe(map(response => ({ items: response.body ?? [], total: Number(response.headers.get('X-Total-Count') ?? 0) })));
  }

  deposit(amount: number): Observable<Entry> {
    return this.http.post<Entry>(`${this.base}/accounts/me/deposits`, { amount });
  }

  preview(pixCode: string): Observable<PixPreview> {
    return this.http.post<PixPreview>(`${this.base}/pix/preview`, { pixCode: pixCode.trim() });
  }

  /** The debit card of the account (404 / 14026 when there is none, spec 043). */
  card(): Observable<Card> {
    return this.http.get<Card>(`${this.base}/cards/me`);
  }

  /** A new virtual card: number and CVV shown only now; the old card stops working. */
  issueCard(password: string): Observable<IssuedCard> {
    return this.http.post<IssuedCard>(`${this.base}/cards/me`, { password });
  }

  blockCard(password: string, blocked: boolean): Observable<Card> {
    return this.http.post<Card>(`${this.base}/cards/me/${blocked ? 'block' : 'unblock'}`, { password });
  }

  /** The same idempotencyKey pays only once (a repeated confirmation gets the same receipt). */
  pay(pixCode: string, password: string, idempotencyKey: string): Observable<PixPayment> {
    return this.http.post<PixPayment>(`${this.base}/pix/payments`, { pixCode: pixCode.trim(), password },
      { headers: { 'Idempotency-Key': idempotencyKey } });
  }
}
