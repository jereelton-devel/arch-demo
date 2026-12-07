import { Seat } from '../models';
import { countByStatus, seatRows } from './seat-map';

describe('seat map', () => {
  const seat = (code: string, status: Seat['status'] = 'AVAILABLE'): Seat => ({ code, status, kind: 'STANDARD' });

  it('groups the seats by row, ordered by number', () => {
    const rows = seatRows([seat('B2'), seat('A10'), seat('A2'), seat('B1'), seat('A1')]);
    expect(rows.map(r => r.row)).toEqual(['A', 'B']);
    expect(rows[0].seats.map(s => s.code)).toEqual(['A1', 'A2', 'A10']);
  });

  it('counts the seats by status', () => {
    expect(countByStatus([seat('A1'), seat('A2', 'SOLD'), seat('A3', 'RESERVED'), seat('A4', 'SOLD')]))
      .toEqual({ AVAILABLE: 1, RESERVED: 1, SOLD: 2 });
  });
});
