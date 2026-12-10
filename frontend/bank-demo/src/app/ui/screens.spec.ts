import { HttpErrorResponse } from '@angular/common/http';
import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { BankApi } from '../api/bank-api';
import { SessionStore } from '../api/session-store';
import { PIX_CODE, account, entry, payment, preview } from '../testing/fixtures';
import { CardPage, groupDigits } from './card';
import { Home } from './home';
import { Login } from './login';
import { Pix } from './pix';
import { Statement } from './statement';

type Fake = Record<keyof BankApi, ReturnType<typeof vi.fn>>;

const bankError = (status: number, errorCode: number) =>
  throwError(() => new HttpErrorResponse({ status, error: { errorCode, message: 'x' } }));

describe('Banco Demo screens', () => {
  let api: Fake;

  beforeEach(() => {
    sessionStorage.clear();
    api = {
      login: vi.fn(), logout: vi.fn(() => of(undefined)), account: vi.fn(() => of(account())),
      statement: vi.fn(() => of({ items: [entry()], total: 1 })), deposit: vi.fn(), preview: vi.fn(), pay: vi.fn(),
      card: vi.fn(), issueCard: vi.fn(), blockCard: vi.fn(),
    } as unknown as Fake;
  });

  async function open<T>(component: Type<T>): Promise<ComponentFixture<T>> {
    TestBed.configureTestingModule({
      imports: [component],
      providers: [provideRouter([]), { provide: BankApi, useValue: api }],
    });
    const fixture = TestBed.createComponent(component);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  }

  const el = (fixture: ComponentFixture<unknown>) => fixture.nativeElement as HTMLElement;
  const type = (fixture: ComponentFixture<unknown>, selector: string, value: string) => {
    const input = el(fixture).querySelector<HTMLInputElement | HTMLTextAreaElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  };
  const submit = async (fixture: ComponentFixture<unknown>) => {
    el(fixture).querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  it('login keeps the session and opens the account; a wrong password is explained', async () => {
    api.login.mockReturnValueOnce(bankError(401, 14001))
      .mockReturnValueOnce(of({ token: 't-1', expiresAt: '2999-01-01T00:00:00', holderName: 'Maria Silva' }));
    const fixture = await open(Login);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    expect(el(fixture).querySelector<HTMLInputElement>('#account')!.value).toBe('12345-6');
    expect(el(fixture).textContent).toContain('senha 123456');

    await submit(fixture);
    expect(el(fixture).textContent).toContain('Preencha agência, conta e senha.');
    expect(api.login).not.toHaveBeenCalled();

    type(fixture, '#password', '000000');
    await submit(fixture);
    expect(el(fixture).textContent).toContain('Agência, conta ou senha incorretas.');
    expect(el(fixture).querySelector<HTMLInputElement>('#password')!.value).toBe('');

    type(fixture, '#password', '123456');
    await submit(fixture);
    expect(api.login).toHaveBeenLastCalledWith('0001', '12345-6', '123456');
    expect(TestBed.inject(SessionStore).loggedIn()).toBe(true);
    expect(navigate).toHaveBeenCalledWith(['/']);
  });

  it('home shows the balance, the last entries and adds demo money', async () => {
    api.deposit.mockReturnValueOnce(bankError(400, 14004)).mockReturnValueOnce(of(entry({ kind: 'DEPOSIT', amount: 100 })));
    const fixture = await open(Home);
    expect(el(fixture).querySelector('[data-testid=balance]')!.textContent).toContain('1.000,00');
    expect(el(fixture).textContent).toContain('Olá, Maria Silva');
    expect(el(fixture).textContent).toContain('Pix enviado · Cine Demo');
    expect(api.statement).toHaveBeenCalledWith(0, 5);

    type(fixture, '#amount', 'abc');
    await submit(fixture);
    expect(el(fixture).textContent).toContain('Informe um valor maior que zero');
    expect(api.deposit).not.toHaveBeenCalled();

    type(fixture, '#amount', '5000');
    await submit(fixture);
    expect(el(fixture).textContent).toContain('até R$ 1.000,00 por vez');

    type(fixture, '#amount', '100,00');
    await submit(fixture);
    expect(api.deposit).toHaveBeenLastCalledWith(100);
    expect(el(fixture).textContent).toContain('adicionados ao seu saldo');
    expect(api.account).toHaveBeenCalledTimes(2);
  });

  it('pix: code, preview of the receiver, password and the receipt, paying once per confirmation', async () => {
    api.preview.mockReturnValueOnce(bankError(422, 14010)).mockReturnValue(of(preview()));
    api.pay.mockReturnValueOnce(bankError(401, 14014)).mockReturnValueOnce(of(payment()));
    const fixture = await open(Pix);
    expect(el(fixture).textContent).toContain('app CineGate');

    await submit(fixture);
    expect(el(fixture).textContent).toContain('Cole o código Pix.');

    type(fixture, '#code', 'wrong');
    await submit(fixture);
    expect(el(fixture).textContent).toContain('Código Pix não reconhecido');

    type(fixture, '#code', ` ${PIX_CODE} `);
    await submit(fixture);
    expect(api.preview).toHaveBeenLastCalledWith(PIX_CODE);
    expect(el(fixture).querySelector('[data-testid=receiver]')!.textContent).toBe('Cine Demo');
    expect(el(fixture).querySelector('[data-testid=amount]')!.textContent).toContain('50,00');
    expect(el(fixture).textContent).toContain('O Ultimo Algoritmo');

    await submit(fixture);
    expect(el(fixture).textContent).toContain('Digite a senha para confirmar.');
    type(fixture, '#password', '000000');
    await submit(fixture);
    expect(el(fixture).textContent).toContain('Senha incorreta.');
    type(fixture, '#password', '123456');
    await submit(fixture);

    const keys = api.pay.mock.calls.map(call => call[2]);
    expect(keys[0]).toBe(keys[1]);
    expect(el(fixture).querySelector('[data-testid=result-SETTLED]')!.textContent).toContain('Cine Demo recebeu o pagamento');
    expect(el(fixture).textContent).toContain('E99999999202612092200abcdefghijk');
  });

  it('pix returned by the receiver or still being told', async () => {
    api.preview.mockReturnValue(of(preview()));
    api.pay.mockReturnValueOnce(of(payment({ status: 'RETURNED', returnReason: 'CHARGE_EXPIRED' })))
      .mockReturnValueOnce(of(payment({ status: 'PENDING_NOTICE' })));
    const fixture = await open(Pix);
    const payOnce = async () => {
      type(fixture, '#code', PIX_CODE);
      await submit(fixture);
      type(fixture, '#password', '123456');
      await submit(fixture);
    };
    await payOnce();
    expect(el(fixture).querySelector('[data-testid=result-RETURNED]')!.textContent)
      .toContain('Cine Demo não aceitou o pagamento: a cobrança expirou. O valor voltou para a sua conta.');

    el(fixture).querySelector<HTMLButtonElement>('button.secondary')!.click();
    fixture.detectChanges();
    await payOnce();
    expect(el(fixture).querySelector('[data-testid=result-PENDING_NOTICE]')!.textContent).toContain('o dinheiro volta');
    const keys = api.pay.mock.calls.map(call => call[2]);
    expect(keys[0]).not.toBe(keys[1]);
  });

  it('statement pages through the entries', async () => {
    api.statement.mockImplementation((page: number): Observable<unknown> =>
      of({ items: [entry({ id: `e-${page}`, kind: page ? 'DEPOSIT' : 'PIX_RETURN', returnReason: page ? null : 'CHARGE_EXPIRED' })], total: 15 }));
    const fixture = await open(Statement);
    expect(el(fixture).textContent).toContain('Página 1 de 2');
    expect(el(fixture).textContent).toContain('Pix devolvido');
    expect(el(fixture).textContent).toContain('a cobrança expirou');
    const [previous, next] = Array.from(el(fixture).querySelectorAll<HTMLButtonElement>('.pager button'));
    expect(previous.disabled).toBe(true);
    next.click();
    fixture.detectChanges();
    expect(api.statement).toHaveBeenLastCalledWith(1, 10);
    expect(el(fixture).textContent).toContain('Página 2 de 2');
    expect(el(fixture).textContent).toContain('Saldo de demonstração');
  });
  it('virtual debit card: shown once, then masked; blocked with the password (spec 043)', async () => {
    const issued = { number: '5067991234567898', cvv: '321', expiry: '12/31', holderName: 'Maria Silva', last4: '7898',
      status: 'ACTIVE' as const };
    api.card.mockReturnValue(bankError(404, 14026));
    api.issueCard.mockReturnValueOnce(bankError(401, 14014)).mockReturnValueOnce(of(issued));
    api.blockCard.mockReturnValue(of({ last4: '7898', expiry: '12/31', holderName: 'Maria Silva', status: 'BLOCKED' }));
    const fixture = await open(CardPage);
    expect(el(fixture).querySelector('[data-testid=none]')).not.toBeNull();
    expect(el(fixture).querySelector('.alert.error')).toBeNull();

    el(fixture).querySelector<HTMLButtonElement>('[data-testid=issue]')!.click();
    fixture.detectChanges();
    await submit(fixture);
    expect(el(fixture).textContent).toContain('Digite a senha para confirmar.');
    expect(api.issueCard).not.toHaveBeenCalled();
    type(fixture, '#password', '000000');
    await submit(fixture);
    expect(el(fixture).textContent).toContain('Senha incorreta.');
    type(fixture, '#password', '123456');
    await submit(fixture);
    expect(api.issueCard).toHaveBeenLastCalledWith('123456');
    expect(el(fixture).querySelector('[data-testid=number]')!.textContent).toContain('5067 9912 3456 7898');
    expect(el(fixture).querySelector('[data-testid=cvv]')!.textContent).toBe('321');

    el(fixture).querySelector<HTMLButtonElement>('[data-testid=done]')!.click();
    fixture.detectChanges();
    expect(el(fixture).textContent).not.toContain('5067 9912');
    expect(el(fixture).querySelector('[data-testid=masked]')!.textContent).toContain('•••• 7898');

    el(fixture).querySelector<HTMLButtonElement>('[data-testid=toggle]')!.click();
    fixture.detectChanges();
    type(fixture, '#password', '123456');
    await submit(fixture);
    expect(api.blockCard).toHaveBeenCalledWith('123456', true);
    expect(el(fixture).querySelector('[data-testid=status]')!.textContent).toContain('Bloqueado');
    expect(el(fixture).querySelector('[data-testid=toggle]')!.textContent).toContain('Desbloquear');
    expect(groupDigits('1234567890')).toBe('1234 5678 90');
  });

  it('statement shows debit card purchases as money out and refunds as money in', async () => {
    api.statement.mockReturnValue(of({ items: [entry({ id: 'e-1', kind: 'CARD_DEBIT', endToEndId: null }),
      entry({ id: 'e-2', kind: 'CARD_REFUND', endToEndId: null })], total: 2 }));
    const fixture = await open(Statement);
    const text = el(fixture).textContent!;
    expect(text).toContain('Compra no débito');
    expect(text).toContain('Estorno no débito');
    expect(el(fixture).querySelectorAll('.out').length).toBe(1);
    expect(el(fixture).querySelectorAll('.in').length).toBe(1);
  });
});
