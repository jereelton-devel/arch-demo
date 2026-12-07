import 'json.dart';

/// Address of a cinema (spec 036), told by the platform's partner registration.
class CinemaAddress {
  const CinemaAddress({
    required this.postalCode,
    required this.street,
    required this.number,
    required this.district,
    required this.city,
    required this.state,
  });

  final String postalCode;
  final String street;
  final String number;
  final String district;
  final String city;
  final String state;

  /// "Avenida Paulista, 1000 - Bela Vista, São Paulo - SP, 01310-100" (also the query of the external map).
  String get full => '$street, $number - $district, $city - $state, $postalCode';

  factory CinemaAddress.fromJson(Map<String, dynamic> json) => CinemaAddress(
        postalCode: json['postalCode'] as String? ?? '',
        street: json['street'] as String? ?? '',
        number: json['number'] as String? ?? '',
        district: json['district'] as String? ?? '',
        city: json['city'] as String? ?? '',
        state: json['state'] as String? ?? '',
      );
}

class Partner {
  const Partner({required this.id, required this.code, required this.name, this.address});

  final String id;
  final String code;
  final String name;

  /// Null when the cinema has no address yet (it then only shows under "all cities").
  final CinemaAddress? address;

  factory Partner.fromJson(Map<String, dynamic> json) => Partner(
        id: json['id'] as String,
        code: json['code'] as String? ?? '',
        name: json['name'] as String,
        address: json['address'] is Map<String, dynamic> ? CinemaAddress.fromJson(json['address']) : null,
      );
}

class TicketType {
  const TicketType({required this.code, required this.label, required this.price});

  final String code;
  final String label;
  final double price;

  factory TicketType.fromJson(Map<String, dynamic> json) => TicketType(
      code: json['code'] as String, label: json['label'] as String? ?? json['code'] as String, price: money(json['price']));
}

enum SeatStatus { available, reserved, sold }

enum SeatKind { standard, wheelchair, companion }

class Seat {
  const Seat({required this.code, required this.status, required this.kind});

  final String code;
  final SeatStatus status;
  final SeatKind kind;

  bool get isFree => status == SeatStatus.available;

  factory Seat.fromJson(Map<String, dynamic> json) => Seat(
        code: json['code'] as String,
        status: switch (json['status']) {
          'AVAILABLE' => SeatStatus.available,
          'RESERVED' => SeatStatus.reserved,
          _ => SeatStatus.sold,
        },
        kind: switch (json['kind']) {
          'WHEELCHAIR' => SeatKind.wheelchair,
          'COMPANION' => SeatKind.companion,
          _ => SeatKind.standard,
        },
      );
}

class Showtime {
  const Showtime({
    required this.id,
    required this.partnerId,
    required this.movieTitle,
    required this.room,
    required this.startsAt,
    required this.endsAt,
    required this.price,
    required this.ticketTypes,
    required this.seats,
    this.posterUrl,
    this.bannerUrl,
  });

  final String id;
  final String partnerId;
  final String movieTitle;
  final String room;
  final DateTime startsAt;

  /// End told by the partner (spec 033); null when the partner does not tell it.
  final DateTime? endsAt;
  final double price;
  final List<TicketType> ticketTypes;

  /// Only in the showtime detail.
  final List<Seat> seats;

  /// Media sent by the partner (spec 036): poster 2:3 and landscape banner (image, animation or video).
  final String? posterUrl;
  final String? bannerUrl;

  double get lowestPrice =>
      ticketTypes.isEmpty ? price : ticketTypes.map((t) => t.price).reduce((a, b) => a < b ? a : b);

  factory Showtime.fromJson(Map<String, dynamic> json, String partnerId) => Showtime(
        id: json['id'].toString(),
        partnerId: partnerId,
        movieTitle: json['movieTitle'] as String,
        room: json['room'] as String? ?? '',
        startsAt: utc(json['startsAt'])!,
        endsAt: utc(json['endsAt']),
        price: money(json['price']),
        ticketTypes: listOf(json['ticketTypes'], TicketType.fromJson),
        seats: listOf(json['seats'], Seat.fromJson),
        posterUrl: json['posterUrl'] as String?,
        bannerUrl: json['bannerUrl'] as String?,
      );
}
