import { Seat } from '../models';

export interface SeatRow {
  row: string;
  seats: Seat[];
}

/** Seats grouped by row (letter) and ordered by number: "A1, A2 ... B1" -> rows A and B. */
export function seatRows(seats: Seat[]): SeatRow[] {
  const rows = new Map<string, Seat[]>();
  for (const seat of seats) {
    const match = /^([A-Z]+)(\d+)$/.exec(seat.code);
    const row = match ? match[1] : seat.code;
    if (!rows.has(row)) {
      rows.set(row, []);
    }
    rows.get(row)!.push(seat);
  }
  const number = (code: string) => Number((/\d+$/.exec(code) || ['0'])[0]);
  return Array.from(rows.entries())
    .sort(([a], [b]) => a.length - b.length || a.localeCompare(b))
    .map(([row, list]) => ({ row, seats: list.sort((a, b) => number(a.code) - number(b.code)) }));
}

export function countByStatus(seats: Seat[]): Record<Seat['status'], number> {
  const count = { AVAILABLE: 0, RESERVED: 0, SOLD: 0 };
  for (const seat of seats) {
    count[seat.status]++;
  }
  return count;
}
