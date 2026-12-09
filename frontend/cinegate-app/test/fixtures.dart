import 'package:cinegate_app/models/catalog.dart';
import 'package:cinegate_app/models/order.dart';

/// Fixed "now" of the tests (UTC).
final now = DateTime.utc(2026, 12, 8, 18, 0);

const partnerId = '17ead6b6-83f2-4d0a-8ae7-966a0be46031';
const centroId = '8f848494-4d2e-448d-bcbb-18e53ca773ab';

const cineDemo = Partner(
  id: partnerId,
  code: 'CINE-DEMO',
  name: 'Cine Demo',
  address: CinemaAddress(
      postalCode: '01310-100',
      street: 'Avenida Paulista',
      number: '1000',
      district: 'Bela Vista',
      city: 'São Paulo',
      state: 'SP'),
);

const cineCentro = Partner(
  id: centroId,
  code: 'CINE-CENTRO',
  name: 'Cine Demo Centro',
  address: CinemaAddress(
      postalCode: '20050-008',
      street: 'Rua da Carioca',
      number: '50',
      district: 'Centro',
      city: 'Rio de Janeiro',
      state: 'RJ'),
);
const orderId = '00000000-0000-4000-8000-000000000003';

Seat seat(String code, {SeatStatus status = SeatStatus.available, SeatKind kind = SeatKind.standard}) =>
    Seat(code: code, status: status, kind: kind);

const ticketTypes = [
  TicketType(code: 'INTEIRA', label: 'Inteira', price: 30),
  TicketType(code: 'MEIA_ESTUDANTE', label: 'Meia-entrada estudante', price: 15),
];

Showtime showtime({
  String id = '1',
  String title = 'O Ultimo Algoritmo',
  DateTime? startsAt,
  DateTime? endsAt,
  List<Seat>? seats,
  String partner = partnerId,
  String? posterUrl,
  String? bannerUrl,
  List<TicketType> types = ticketTypes,
  MovieDetails? movie,
}) {
  final start = startsAt ?? now.add(const Duration(hours: 1));
  return Showtime(
    id: id,
    partnerId: partner,
    movieTitle: title,
    room: 'Sala 1',
    startsAt: start,
    endsAt: endsAt,
    price: 30,
    ticketTypes: types,
    posterUrl: posterUrl,
    bannerUrl: bannerUrl,
    movie: movie,
    seats: seats ??
        [
          for (final row in ['A', 'B'])
            for (var n = 1; n <= 5; n++) seat('$row$n')
        ],
  );
}

Order orderOf({String status = 'RESERVED', Map<String, dynamic> extra = const {}}) => Order.fromJson({
      'id': orderId,
      'partnerId': partnerId,
      'showtimeId': '1',
      'movieTitle': 'O Ultimo Algoritmo',
      'startsAt': '2026-12-08T19:00:00',
      'endsAt': '2026-12-08T21:00:00',
      'seats': ['A1', 'A2'],
      'ticketTypes': [
        {'code': 'INTEIRA', 'label': 'Inteira', 'price': 30.0},
        {'code': 'MEIA_ESTUDANTE', 'label': 'Meia-entrada estudante', 'price': 15.0},
      ],
      'items': status == 'RESERVED'
          ? []
          : [
              {'seat': 'A1', 'ticketType': 'INTEIRA', 'price': 30.0},
              {'seat': 'A2', 'ticketType': 'MEIA_ESTUDANTE', 'price': 15.0},
            ],
      'total': status == 'RESERVED' ? null : 45.0,
      'expiresAt': '2026-12-08T18:10:00',
      'status': status,
      'tickets': status == 'PAID'
          ? [
              {'seat': 'A1', 'code': 'TK-AAAA1111'},
              {'seat': 'A2', 'code': 'TK-BBBB2222'},
            ]
          : [],
      ...extra,
    });
