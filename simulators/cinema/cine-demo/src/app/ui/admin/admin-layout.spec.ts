import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { PartnerApi } from '../../api/partner-api';
import { DemoSettings } from '../../models';
import { AdminLayout } from './admin-layout';

describe('AdminLayout (back-office header)', () => {
  let fixture: ComponentFixture<AdminLayout>;
  const page = () => fixture.nativeElement as HTMLElement;

  async function open(settings: () => ReturnType<PartnerApi['settings']>) {
    TestBed.configureTestingModule({
      imports: [AdminLayout],
      providers: [provideRouter([]), { provide: PartnerApi, useValue: { settings: vi.fn(settings) } }],
    });
    fixture = TestBed.createComponent(AdminLayout);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  afterEach(() => fixture?.destroy());

  it('shows the cinema of the key and where it is', async () => {
    const settings: DemoSettings = {
      cinemaCode: 'CINE-CENTRO', cinemaName: 'Cine Demo Centro',
      cinemaDistrict: 'Centro', cinemaCity: 'Rio de Janeiro', cinemaState: 'RJ',
    };
    await open(() => of(settings));
    const cinema = page().querySelector('[data-testid="cinema"]')!.textContent!.replace(/\s+/g, ' ').trim();
    expect(cinema).toBe('Cinema: Cine Demo Centro · Centro, Rio de Janeiro – RJ');
  });

  it('without the place, only the name; without the settings, nothing', async () => {
    await open(() => of({ cinemaName: 'Cine Demo' }));
    expect(page().querySelector('[data-testid="cinema"]')!.textContent!.trim()).toBe('Cinema: Cine Demo');
    expect(page().querySelector('[data-testid="cinema-place"]')).toBeNull();
    fixture.destroy();
    TestBed.resetTestingModule();

    await open(() => throwError(() => new Error('demo controls off')));
    expect(page().querySelector('[data-testid="cinema"]')).toBeNull();
  });
});
