import '../models/catalog.dart';

/// What the app shows about the sale of a showtime (spec 033). The rule itself is in CINEGATE-ORDER (5025-5027);
/// the app only anticipates it, with the same numbers.
enum SaleState { open, lateSale, closed }

const closeBeforeEnd = Duration(minutes: 40);

SaleState saleStateOf(Showtime showtime, DateTime now) {
  final closesAt = showtime.endsAt == null ? showtime.startsAt : showtime.endsAt!.subtract(closeBeforeEnd);
  if (!now.isBefore(closesAt)) return SaleState.closed;
  if (!now.isBefore(showtime.startsAt)) return SaleState.lateSale;
  return SaleState.open;
}

/// Still on sale now: not started yet, or started and still sold with the acceptance (late sale). A showtime closed
/// for sale (40 min before the end, or already over) is left out of the lists of a cinema.
bool isOnSale(Showtime showtime, DateTime now) => saleStateOf(showtime, now) != SaleState.closed;

/// The showtimes still on sale, in the same order.
List<Showtime> onSale(Iterable<Showtime> showtimes, DateTime now) => [
      for (final s in showtimes)
        if (isOnSale(s, now)) s
    ];

/// Whole minutes since the start (0 before it).
int minutesSinceStart(Showtime showtime, DateTime now) {
  final elapsed = now.difference(showtime.startsAt);
  return elapsed.isNegative ? 0 : elapsed.inMinutes;
}

/// Share of the room free now (0..1); the late sale needs 60% (spec 033).
double freeRatio(List<Seat> seats) => seats.isEmpty ? 0 : seats.where((s) => s.isFree).length / seats.length;

const lateSaleMinFreeRatio = 0.60;
