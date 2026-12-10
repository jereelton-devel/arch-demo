import { cinemaPlace } from './cinema';

describe('cinemaPlace', () => {
  it('district, city and state, as in the CineGate app', () => {
    expect(cinemaPlace({ cinemaDistrict: 'Centro', cinemaCity: 'Rio de Janeiro', cinemaState: 'RJ' }))
      .toBe('Centro, Rio de Janeiro – RJ');
  });

  it('only what is known', () => {
    expect(cinemaPlace({ cinemaCity: 'São Paulo', cinemaState: 'SP' })).toBe('São Paulo – SP');
    expect(cinemaPlace({ cinemaDistrict: 'Bela Vista', cinemaState: ' ' })).toBe('Bela Vista');
    expect(cinemaPlace({ cinemaName: 'Cine Demo' })).toBeNull();
  });
});
