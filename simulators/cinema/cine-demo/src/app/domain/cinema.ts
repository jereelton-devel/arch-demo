import { DemoSettings } from '../models';

/** Where the cinema of the key is, as the CineGate app shows it: "Centro, Rio de Janeiro – RJ"; null when unknown. */
export function cinemaPlace(settings: DemoSettings): string | null {
  const city = [settings.cinemaCity, settings.cinemaState].filter(part => !!part?.trim()).join(' – ');
  const place = [settings.cinemaDistrict, city].filter(part => !!part?.trim()).join(', ');
  return place || null;
}
