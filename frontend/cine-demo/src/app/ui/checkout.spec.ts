import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { CheckoutApi } from '../api/checkout-api';
import { checkoutCharge } from '../testing/fixtures';
import { Checkout } from './checkout';

describe('Checkout (card)', () => {
  let api: { charge: ReturnType<typeof vi.fn>; payWithCard: ReturnType<typeof vi.fn>; payWithDebit: ReturnType<typeof vi.fn> };
  let fixture: ComponentFixture<Checkout>;

  async function open(chargeId = 'c-1') {
    TestBed.configureTestingModule({
      imports: [Checkout],
      providers: [provideRouter([]), { provide: CheckoutApi, useValue: api }],
    });
    fixture = TestBed.createComponent(Checkout);
    fixture.componentRef.setInput('chargeId', chargeId);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const type = (id: string, value: string) => {
    const input = page().querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  };
  const submit = async () => {
    page().querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  beforeEach(() => {
    api = { charge: vi.fn(() => of(checkoutCharge())), payWithCard: vi.fn(), payWithDebit: vi.fn() };
  });

  it('shows the purchase, the time left and the test cards', async () => {
    await open();
    const text = page().textContent!;
    expect(text).toContain('O Ultimo Algoritmo');
    expect(text).toContain('A1, A2');
    expect(page().querySelector('[data-testid=total]')!.textContent).toContain('50,00');
    expect(text).toContain('Tempo para pagar');
    expect(text).toContain('4000 0000 0000 0002');
    expect(text).toContain('não são guardados nem enviados à plataforma CineGate');
  });

  it('points the invalid fields and does not send the card', async () => {
    await open();
    type('holder', 'MARIA SILVA');
    type('number', '4111 1111 1111 1112');
    type('expiry', '12/30');
    type('cvv', '123');
    await submit();
    expect(page().textContent).toContain('Número de cartão inválido.');
    expect(api.payWithCard).not.toHaveBeenCalled();
  });

  it('pays with the test card and shows the paid page with the invoice', async () => {
    api.payWithCard.mockReturnValue(of(checkoutCharge({ status: 'PAID', invoiceNumber: 'NFP-1234' })));
    await open();
    type('holder', 'MARIA SILVA');
    type('number', '4111111111111111');
    type('expiry', '1230');
    type('cvv', '123');
    expect(page().querySelector<HTMLInputElement>('#number')!.value).toBe('4111 1111 1111 1111');
    expect(page().querySelector<HTMLInputElement>('#expiry')!.value).toBe('12/30');
    await submit();
    expect(api.payWithCard).toHaveBeenCalledWith('c0ffee00-0000-4000-8000-000000000001',
      { holder: 'MARIA SILVA', number: '4111 1111 1111 1111', expiry: '12/30', cvv: '123' });
    expect(page().querySelector('[data-testid=result-paid]')).not.toBeNull();
    expect(page().textContent).toContain('NFP-1234');
  });

  it('shows the refused and the expired pages instead of the form', async () => {
    api.charge.mockReturnValue(of(checkoutCharge({ status: 'REFUSED' })));
    await open();
    expect(page().querySelector('[data-testid=result-refused]')).not.toBeNull();
    expect(page().querySelector('form')).toBeNull();

    TestBed.resetTestingModule();
    api.charge.mockReturnValue(of(checkoutCharge({ status: 'EXPIRED' })));
    await open();
    expect(page().querySelector('[data-testid=result-expired]')).not.toBeNull();
  });

  it('debit card: no test cards, the bank declines with a reason and the form stays to try again (spec 043)', async () => {
    api.charge.mockReturnValue(of(checkoutCharge({ method: 'DEBIT_CARD' })));
    api.payWithDebit.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 422,
      error: { errorCode: 9027, message: 'Debit card declined', reason: 'INSUFFICIENT_BALANCE' } })))
      .mockReturnValueOnce(of(checkoutCharge({ method: 'DEBIT_CARD', status: 'PAID', invoiceNumber: 'NFP-9' })));
    await open();
    expect(page().textContent).toContain('Pagamento no débito');
    expect(page().querySelector('[data-testid=debit-hint]')).not.toBeNull();
    expect(page().textContent).not.toContain('4000 0000 0000 0002');

    type('holder', 'MARIA SILVA');
    type('number', '5067991234567898');
    type('expiry', '12/31');
    type('cvv', '123');
    await submit();
    expect(api.payWithDebit).toHaveBeenCalledWith('c0ffee00-0000-4000-8000-000000000001',
      { holder: 'MARIA SILVA', number: '5067 9912 3456 7898', expiry: '12/31', cvv: '123' });
    expect(api.payWithCard).not.toHaveBeenCalled();
    expect(page().textContent).toContain('O banco recusou: saldo insuficiente.');
    expect(page().querySelector('form')).not.toBeNull();

    await submit();
    expect(page().querySelector('[data-testid=result-paid]')).not.toBeNull();
  });

  it('sends a PIX charge to the bank of the customer and explains an unknown charge', async () => {
    api.charge.mockReturnValue(of(checkoutCharge({ method: 'PIX' })));
    await open();
    expect(page().textContent).toContain('Esta cobrança é por PIX');

    TestBed.resetTestingModule();
    api.charge.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404, error: { errorCode: 9013 } })));
    await open('nope');
    expect(page().textContent).toContain('Não encontramos esta cobrança');
  });
});
