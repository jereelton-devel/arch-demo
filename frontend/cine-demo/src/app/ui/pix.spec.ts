import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { CheckoutApi } from '../api/checkout-api';
import { checkoutCharge } from '../testing/fixtures';
import { Pix } from './pix';

describe('Pix (simulated bank app)', () => {
  const code = 'PIX-PARTNER-SIM|c0ffee00-0000-4000-8000-000000000001|50.00';
  let api: { chargeOfPixCode: ReturnType<typeof vi.fn>; payWithPix: ReturnType<typeof vi.fn> };
  let fixture: ComponentFixture<Pix>;
  const page = () => fixture.nativeElement as HTMLElement;
  const stable = async () => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function open(codeParam?: string) {
    TestBed.configureTestingModule({ imports: [Pix], providers: [{ provide: CheckoutApi, useValue: api }] });
    fixture = TestBed.createComponent(Pix);
    if (codeParam) {
      fixture.componentRef.setInput('code', codeParam);
    }
    await stable();
  }

  beforeEach(() => {
    api = { chargeOfPixCode: vi.fn(() => of(checkoutCharge({ method: 'PIX' }))), payWithPix: vi.fn() };
  });

  it('finds the charge of the pasted code and pays it', async () => {
    api.payWithPix.mockReturnValue(of(checkoutCharge({ method: 'PIX', status: 'PAID' })));
    await open();
    const textarea = page().querySelector<HTMLTextAreaElement>('#pix-code')!;
    textarea.value = code;
    textarea.dispatchEvent(new Event('input'));
    await stable();
    page().querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    await stable();
    expect(api.chargeOfPixCode).toHaveBeenCalledWith(code);
    expect(page().textContent).toContain('Recebedor: Cine Demo');

    const pay = Array.from(page().querySelectorAll('button')).find(b => b.textContent!.includes('Pagar'))!;
    pay.click();
    await stable();
    expect(api.payWithPix).toHaveBeenCalledWith('c0ffee00-0000-4000-8000-000000000001', code, true);
    expect(page().querySelector('[data-testid=pix-PAID]')).not.toBeNull();
  });

  it('comes with the code filled (?code=) and can refuse', async () => {
    api.payWithPix.mockReturnValue(of(checkoutCharge({ method: 'PIX', status: 'REFUSED' })));
    await open(code);
    Array.from(page().querySelectorAll('button')).find(b => b.textContent!.includes('Recusar'))!.click();
    await stable();
    expect(api.payWithPix).toHaveBeenCalledWith(expect.any(String), code, false);
    expect(page().querySelector('[data-testid=pix-REFUSED]')).not.toBeNull();
  });

  it('explains a code that is not of a charge, and a charge no longer pending', async () => {
    api.chargeOfPixCode.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 422, error: { errorCode: 9021 } })));
    await open('wrong');
    expect(page().textContent).toContain('O código PIX não corresponde a uma cobrança.');

    TestBed.resetTestingModule();
    api.chargeOfPixCode.mockReturnValue(of(checkoutCharge({ method: 'PIX', status: 'PAID' })));
    await open(code);
    expect(page().textContent).toContain('não está mais aguardando pagamento: Paga');
  });
});
