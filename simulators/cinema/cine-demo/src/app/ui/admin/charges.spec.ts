import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { PartnerApi } from '../../api/partner-api';
import { backOfficeCharge } from '../../testing/fixtures';
import { Charges } from './charges';

describe('Charges (back-office)', () => {
  let api: { charges: ReturnType<typeof vi.fn>; payCharge: ReturnType<typeof vi.fn>; issueInvoice: ReturnType<typeof vi.fn> };
  let fixture: ComponentFixture<Charges>;
  const page = () => fixture.nativeElement as HTMLElement;
  const buttons = () => Array.from(page().querySelectorAll('tbody button')).map(b => b.textContent!.trim());

  async function open() {
    TestBed.configureTestingModule({ imports: [Charges], providers: [{ provide: PartnerApi, useValue: api }] });
    fixture = TestBed.createComponent(Charges);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  afterEach(() => fixture?.destroy());

  it('offers the demo actions of a pending charge and sends them', async () => {
    api = {
      charges: vi.fn(() => of([backOfficeCharge()])),
      payCharge: vi.fn(() => of(backOfficeCharge({ status: 'PAID' }))),
      issueInvoice: vi.fn(),
    };
    await open();
    expect(page().textContent).toContain('Microsservicos em Marte');
    expect(buttons()).toEqual(['Aprovar', 'Aprovar sem nota', 'Recusar', 'Aprovar atrasado']);
    (page().querySelector('tbody button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(api.payCharge).toHaveBeenCalledWith('c0ffee00-0000-4000-8000-000000000002', true, true, false);
    expect(page().textContent).toContain('Cobrança paga.');
  });

  it('issues the invoice of a paid charge without one, and shows a canceled invoice', async () => {
    api = {
      charges: vi.fn(() => of([
        backOfficeCharge({ status: 'PAID' }),
        backOfficeCharge({ chargeId: 'c-2', status: 'REFUNDED', invoiceNumber: 'NFP-9', invoiceCanceledAt: '2026-12-08T20:30:00' }),
      ])),
      payCharge: vi.fn(),
      issueInvoice: vi.fn(() => of(backOfficeCharge({ status: 'PAID', invoiceNumber: 'NFP-1' }))),
    };
    await open();
    expect(buttons()).toEqual(['Emitir nota']);
    expect(page().textContent).toContain('NFP-9 (cancelada)');
    (page().querySelector('tbody button') as HTMLButtonElement).click();
    expect(api.issueInvoice).toHaveBeenCalledWith('c0ffee00-0000-4000-8000-000000000002');
  });
});
