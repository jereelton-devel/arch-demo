import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { PartnerApi } from '../../api/partner-api';
import { showtimeDetail } from '../../testing/fixtures';
import { ShowtimeDetailPage } from './showtime-detail';

describe('ShowtimeDetailPage (room map and box office)', () => {
  let api: Record<string, ReturnType<typeof vi.fn>>;
  let fixture: ComponentFixture<ShowtimeDetailPage>;
  const page = () => fixture.nativeElement as HTMLElement;
  const seat = (code: string) => page().querySelector<HTMLButtonElement>(`button.seat[aria-label^="${code}"]`)!;

  beforeEach(async () => {
    api = {
      showtime: vi.fn(() => of(showtimeDetail())),
      reservations: vi.fn(() => of([{ code: 'res-1', showtimeId: 3, movieTitle: 'X', seats: ['B1'], status: 'RESERVED',
        expiresAt: '2026-12-08T20:10:00', createdAt: '2026-12-08T20:00:00' }])),
      sellAtBoxOffice: vi.fn(() => of(showtimeDetail())),
      releaseAtBoxOffice: vi.fn(() => of({})),
      updateMedia: vi.fn(() => of(showtimeDetail())),
      updateMovie: vi.fn(() => of(showtimeDetail())),
    };
    TestBed.configureTestingModule({
      imports: [ShowtimeDetailPage],
      providers: [provideRouter([]), { provide: PartnerApi, useValue: api }],
    });
    fixture = TestBed.createComponent(ShowtimeDetailPage);
    fixture.componentRef.setInput('id', '3');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('draws the room with the state of each seat', () => {
    expect(page().querySelectorAll('.seat-row').length).toBe(2);
    expect(seat('A1').getAttribute('aria-label')).toBe('A1, Livre');
    expect(seat('A2').disabled).toBe(true);
    expect(seat('A3').getAttribute('aria-label')).toBe('A3 (cadeirante), Livre');
    expect(page().textContent).toContain('2 livres');
  });

  it('sells the selected seats at the box office', () => {
    seat('A1').click();
    seat('A3').click();
    fixture.detectChanges();
    expect(seat('A1').getAttribute('aria-pressed')).toBe('true');
    const sell = Array.from(page().querySelectorAll('button')).find(b => b.textContent!.includes('Vender 2'))!;
    sell.click();
    expect(api['sellAtBoxOffice']).toHaveBeenCalledWith(3, ['A1', 'A3']);
  });

  it('shows the media of the showtime with the preview, video banner included (spec 036)', () => {
    const poster = page().querySelector<HTMLInputElement>('#md-poster')!;
    expect(poster.value).toContain('/posters/microsservicos-em-marte.png');
    expect(page().querySelector('.preview.poster img')!.getAttribute('src')).toContain('microsservicos-em-marte.png');
    const video = page().querySelector<HTMLVideoElement>('.preview.banner video')!;
    expect(video.getAttribute('src')).toContain('.webm');
    expect(video.muted).toBe(true);
  });

  it('saves the media; an empty field removes it', async () => {
    const banner = page().querySelector<HTMLInputElement>('#md-banner')!;
    banner.value = '';
    banner.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(page().querySelector('.preview.banner')!.textContent).toContain('Sem mídia');
    Array.from(page().querySelectorAll('button')).find(b => b.textContent!.includes('Salvar mídia'))!.click();
    expect(api['updateMedia']).toHaveBeenCalledWith(3, {
      posterUrl: 'http://localhost:4300/media/posters/microsservicos-em-marte.png', bannerUrl: null,
    });
  });

  it('edits the movie sheet; blank fields are not sent (spec 036, R14)', async () => {
    const type = (selector: string, value: string) => {
      const field = page().querySelector<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>(selector)!;
      field.value = value;
      field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input'));
    };
    expect(page().textContent).toContain('Ficha do filme no app CineGate');
    expect(page().querySelectorAll('#mv-rating option').length).toBe(7);
    type('#mv-synopsis', '  Uma IA encontra a última linha.  ');
    type('#mv-rating', '12');
    type('#mv-cast', 'Rafael Monteiro\n\nLúcia Andrade');
    type('#mv-year', '2026');
    fixture.detectChanges();
    await fixture.whenStable();
    Array.from(page().querySelectorAll('button')).find(b => b.textContent!.includes('Salvar ficha'))!.click();
    expect(api['updateMovie']).toHaveBeenCalledWith(3, {
      originalTitle: null, synopsis: 'Uma IA encontra a última linha.', ageRating: '12', contentDescriptors: null,
      genres: null, director: null, cast: ['Rafael Monteiro', 'Lúcia Andrade'], country: null, releaseYear: 2026,
      distributor: null, trailerUrl: null,
    });
  });

  it('releases a reservation at the box office', () => {
    Array.from(page().querySelectorAll('button')).find(b => b.textContent!.includes('Liberar no balcão'))!.click();
    expect(api['releaseAtBoxOffice']).toHaveBeenCalledWith('res-1');
  });
});
