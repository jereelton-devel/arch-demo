import { MovieDetails } from '../models';

/** Age ratings accepted by the simulator (Brazilian ClassInd, spec 036 R14). */
export const AGE_RATINGS = ['L', '10', '12', '14', '16', '18'] as const;

/** Movie sheet as typed in the back-office form: lists one item per line, the year as text. */
export interface MovieForm {
  originalTitle: string;
  synopsis: string;
  ageRating: string;
  contentDescriptors: string;
  genres: string;
  director: string;
  cast: string;
  country: string;
  releaseYear: string;
  distributor: string;
  trailerUrl: string;
}

/** The form filled with a sheet (empty fields when there is none). */
export function movieForm(movie: MovieDetails | null | undefined): MovieForm {
  const lines = (items: string[] | null | undefined) => (items ?? []).join('\n');
  return {
    originalTitle: movie?.originalTitle ?? '',
    synopsis: movie?.synopsis ?? '',
    ageRating: movie?.ageRating ?? '',
    contentDescriptors: lines(movie?.contentDescriptors),
    genres: lines(movie?.genres),
    director: movie?.director ?? '',
    cast: lines(movie?.cast),
    country: movie?.country ?? '',
    releaseYear: movie?.releaseYear != null ? String(movie.releaseYear) : '',
    distributor: movie?.distributor ?? '',
    trailerUrl: movie?.trailerUrl ?? '',
  };
}

/** The sheet to send: blank fields and lines become null (every field is optional; all empty removes the sheet). */
export function movieDetails(form: MovieForm): MovieDetails {
  const text = (value: string) => value.trim() || null;
  const list = (value: string) => {
    const items = value.split('\n').map(item => item.trim()).filter(item => item);
    return items.length ? items : null;
  };
  const year = form.releaseYear.trim();
  return {
    originalTitle: text(form.originalTitle),
    synopsis: text(form.synopsis),
    ageRating: text(form.ageRating),
    contentDescriptors: list(form.contentDescriptors),
    genres: list(form.genres),
    director: text(form.director),
    cast: list(form.cast),
    country: text(form.country),
    releaseYear: year && /^\d{1,4}$/.test(year) ? Number(year) : null,
    distributor: text(form.distributor),
    trailerUrl: text(form.trailerUrl),
  };
}
