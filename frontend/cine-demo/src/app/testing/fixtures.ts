import { BackOfficeCharge, CheckoutCharge, ShowtimeDetail } from '../models';

/** Test data of the Cine Demo screens (no network). */
export function checkoutCharge(overrides: Partial<CheckoutCharge> = {}): CheckoutCharge {
  return {
    chargeId: 'c0ffee00-0000-4000-8000-000000000001',
    partnerName: 'Cine Demo',
    method: 'CREDIT_CARD',
    status: 'PENDING',
    amount: 50,
    expiresAt: new Date(Date.now() + 9 * 60 * 1000).toISOString().slice(0, 19),
    movieTitle: 'O Ultimo Algoritmo',
    room: 'Sala 1',
    startsAt: '2026-12-08T20:00:00',
    seats: ['A1', 'A2'],
    ...overrides,
  };
}

export function backOfficeCharge(overrides: Partial<BackOfficeCharge> = {}): BackOfficeCharge {
  return {
    chargeId: 'c0ffee00-0000-4000-8000-000000000002',
    reservationCode: 'r-1',
    method: 'PIX',
    amount: 30,
    status: 'PENDING',
    pixQrCode: 'PIX-PARTNER-SIM|c0ffee00-0000-4000-8000-000000000002|30.00',
    expiresAt: '2026-12-08T20:10:00',
    showtimeId: 3,
    movieTitle: 'Microsservicos em Marte',
    seats: ['B4'],
    createdAt: '2026-12-08T20:00:00',
    ...overrides,
  };
}

export function showtimeDetail(): ShowtimeDetail {
  return {
    id: 3, movieTitle: 'Microsservicos em Marte', room: 'Sala 2', startsAt: '2026-12-08T20:00:00',
    endsAt: '2026-12-08T22:00:00', price: 30, status: 'SCHEDULED', ticketTypes: [],
    posterUrl: 'http://localhost:4300/media/posters/microsservicos-em-marte.png',
    bannerUrl: 'http://localhost:4300/media/banners/microsservicos-em-marte.webm',
    seats: [
      { code: 'A1', status: 'AVAILABLE', kind: 'STANDARD' },
      { code: 'A2', status: 'SOLD', kind: 'STANDARD' },
      { code: 'A3', status: 'AVAILABLE', kind: 'WHEELCHAIR' },
      { code: 'B1', status: 'RESERVED', kind: 'STANDARD' },
    ],
  };
}
