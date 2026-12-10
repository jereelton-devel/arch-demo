/** Contracts of the partner simulator (CINEGATE-PARTNER-SIMULATOR) used by the Cine Demo app. */

export type ChargeMethod = 'PIX' | 'CREDIT_CARD' | 'DEBIT_CARD';
export type ChargeStatus = 'PENDING' | 'PAID' | 'REFUSED' | 'EXPIRED' | 'REFUNDED';

/** Public checkout view of a charge (no reservation code, no transaction). */
export interface CheckoutCharge {
  chargeId: string;
  partnerName: string;
  method: ChargeMethod;
  status: ChargeStatus;
  amount: number;
  expiresAt: string;
  paidAt?: string;
  invoiceNumber?: string;
  movieTitle: string;
  room: string;
  startsAt: string;
  seats: string[];
}

export interface CardPayment {
  holder: string;
  number: string;
  expiry: string;
  cvv: string;
}

export interface TicketType {
  code: string;
  label: string;
  price: number;
}

export interface Showtime {
  id: number;
  movieTitle: string;
  room: string;
  startsAt: string;
  endsAt: string;
  price: number;
  status: 'SCHEDULED' | 'CANCELED';
  ticketTypes: TicketType[];
  /** Media shown by the CineGate app (spec 036): poster 2:3 and landscape banner (image, GIF or video). */
  posterUrl?: string | null;
  bannerUrl?: string | null;
  /** Movie sheet shown by the CineGate app (spec 036, R14); null = none. */
  movie?: MovieDetails | null;
}

/** Movie sheet sent with the showtime (spec 036, R14): every field optional. */
export interface MovieDetails {
  originalTitle?: string | null;
  synopsis?: string | null;
  /** L, 10, 12, 14, 16 or 18. */
  ageRating?: string | null;
  contentDescriptors?: string[] | null;
  genres?: string[] | null;
  director?: string | null;
  cast?: string[] | null;
  country?: string | null;
  releaseYear?: number | null;
  distributor?: string | null;
  trailerUrl?: string | null;
}

export interface Seat {
  code: string;
  status: 'AVAILABLE' | 'RESERVED' | 'SOLD';
  kind: 'STANDARD' | 'WHEELCHAIR' | 'COMPANION';
}

export interface ShowtimeDetail extends Showtime {
  seats: Seat[];
}

export interface NewShowtime {
  movieTitle?: string;
  room?: string;
  startsAt?: string;
  durationMinutes?: number;
  price?: number;
  rows?: number;
  seatsPerRow?: number;
  posterUrl?: string;
  bannerUrl?: string;
}

/** Media of a showtime; null or empty removes it. */
export interface ShowtimeMedia {
  posterUrl: string | null;
  bannerUrl: string | null;
}

export interface Charge {
  chargeId: string;
  reservationCode: string;
  method: ChargeMethod;
  amount: number;
  status: ChargeStatus;
  checkoutUrl?: string;
  pixQrCode?: string;
  expiresAt: string;
  transactionId?: string;
  paidAt?: string;
  refundedAt?: string;
  invoiceNumber?: string;
  invoiceCanceledAt?: string;
}

export interface BackOfficeCharge extends Charge {
  showtimeId: number;
  movieTitle: string;
  seats: string[];
  createdAt: string;
}

export interface BackOfficeReservation {
  code: string;
  showtimeId: number;
  movieTitle: string;
  seats: string[];
  status: 'RESERVED' | 'CONFIRMED' | 'RELEASED' | 'EXPIRED';
  expiresAt?: string;
  createdAt: string;
  charge?: Charge;
}

export const EVENT_TYPES = [
  'RESERVATION_EXPIRED', 'RESERVATION_RELEASED', 'SHOWTIME_CANCELED', 'SEATS_CHANGED', 'CHARGE_PAID',
  'CHARGE_REFUSED', 'CHARGE_EXPIRED', 'CHARGE_REFUNDED', 'INVOICE_ISSUED', 'INVOICE_CANCELED',
] as const;
export type PartnerEventType = (typeof EVENT_TYPES)[number];

export interface PartnerEvent {
  eventId: string;
  type: PartnerEventType;
  occurredAt: string;
  showtimeId: string;
  reservationCode?: string;
  seats?: string[];
  charge?: { chargeId: string; method: ChargeMethod; amount: number; transactionId?: string; invoiceNumber?: string };
}

export interface NewEvent {
  eventId?: string;
  type: PartnerEventType;
  showtimeId: number;
  reservationCode?: string;
  seats?: string[];
  occurredAt?: string;
  validSignature?: boolean;
  timestampSkewSeconds?: number;
}

export interface EventDelivery {
  event: PartnerEvent;
  delivered: boolean;
  platformStatus: number;
  platformBody?: string;
}

export const FAULT_OPERATIONS = [
  'SHOWTIMES', 'SHOWTIME', 'RESERVE', 'CONFIRM', 'RELEASE', 'CHARGE', 'CHARGE_STATUS', 'CHARGE_REFUND',
] as const;
export type FaultOperation = (typeof FAULT_OPERATIONS)[number];
export type FaultMode = 'DELAY' | 'ERROR' | 'REJECT';

export interface Fault {
  operation: FaultOperation;
  mode: FaultMode;
  delayMs?: number;
  status?: number;
  times?: number;
}

export interface DemoSettings {
  holdSeconds?: number | null;
  effectiveHoldSeconds?: number;
  /** Cinema of the key used (spec 036: one simulator serves several cinemas). */
  cinemaCode?: string;
  cinemaName?: string;
  /** Where the cinema of the key is: shown next to the name, so the key in use is clear. */
  cinemaDistrict?: string | null;
  cinemaCity?: string | null;
  cinemaState?: string | null;
}
