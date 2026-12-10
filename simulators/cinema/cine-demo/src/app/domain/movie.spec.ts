import { movieDetails, movieForm } from './movie';

describe('movie sheet form (spec 036, R14)', () => {
  it('fills the form with a sheet, lists one item per line', () => {
    const form = movieForm({ synopsis: 'Sinopse.', genres: ['Drama', 'Suspense'], releaseYear: 2026, cast: null });
    expect(form.synopsis).toBe('Sinopse.');
    expect(form.genres).toBe('Drama\nSuspense');
    expect(form.releaseYear).toBe('2026');
    expect(form.cast).toBe('');
    expect(movieForm(null).director).toBe('');
  });

  it('sends only what was typed: blank fields and lines are null', () => {
    const form = movieForm(null);
    form.synopsis = '  Uma IA.  ';
    form.cast = 'Rafael Monteiro\n\n  Lúcia Andrade  ';
    form.ageRating = '12';
    form.releaseYear = ' 2026 ';
    const sheet = movieDetails(form);
    expect(sheet.synopsis).toBe('Uma IA.');
    expect(sheet.cast).toEqual(['Rafael Monteiro', 'Lúcia Andrade']);
    expect(sheet.ageRating).toBe('12');
    expect(sheet.releaseYear).toBe(2026);
    expect(sheet.genres).toBeNull();
    expect(sheet.trailerUrl).toBeNull();
  });

  it('an empty form removes the sheet', () => {
    expect(Object.values(movieDetails(movieForm(null))).every(value => value === null)).toBe(true);
  });
});
