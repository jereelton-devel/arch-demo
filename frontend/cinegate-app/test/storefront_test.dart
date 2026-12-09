import 'package:cinegate_app/domain/storefront.dart';
import 'package:cinegate_app/models/catalog.dart';
import 'package:cinegate_app/ui/screens/cinemas_screen.dart';
import 'package:flutter_test/flutter_test.dart';

import 'fixtures.dart';

void main() {
  const sp = City('São Paulo', 'SP');
  const rj = City('Rio de Janeiro', 'RJ');

  Catalog catalog() => Catalog([
        cineDemo,
        cineCentro
      ], {
        partnerId: [
          showtime(id: '1', title: 'O Último Algoritmo', bannerUrl: 'http://m/b.gif'),
          showtime(id: '2', title: 'Cache Inválido', startsAt: now.add(const Duration(hours: 3))),
          showtime(
              id: '3',
              title: 'Encerrado',
              startsAt: now.subtract(const Duration(minutes: 90)),
              endsAt: now.add(const Duration(minutes: 30)),
              bannerUrl: 'http://m/e.png'),
        ],
        centroId: [
          showtime(
              id: '9',
              title: 'o ultimo  algoritmo',
              partner: centroId,
              startsAt: now.add(const Duration(minutes: 30)),
              posterUrl: 'http://m/p.png',
              types: const [
                TicketType(code: 'INTEIRA', label: 'Inteira', price: 34),
                TicketType(code: 'PCD', label: 'PCD', price: 17),
              ]),
        ],
      });

  test('slug ignores accents, case and punctuation (D2)', () {
    expect(slugOf('O Último Algoritmo'), 'o-ultimo-algoritmo');
    expect(slugOf('  Microsserviços em Marte!! '), 'microsservicos-em-marte');
    expect(slugOf('Ação: 2'), 'acao-2');
  });

  test('the same movie in two cinemas is one movie, showtimes by start, poster from any of them', () {
    final movies = catalog().movies(null, now);
    /*a movie whose showtimes are all closed is out of the showcase (2026-12-09)*/
    expect(movies.map((m) => m.slug), ['o-ultimo-algoritmo', 'cache-invalido']);
    final movie = movies.first;
    expect(movie.title, 'O Último Algoritmo');
    expect(movie.cinemas.map((c) => c.code), ['CINE-CENTRO', 'CINE-DEMO']);
    expect(movie.showtimes.map((s) => s.showtime.id), ['9', '1']);
    expect(movie.posterUrl, 'http://m/p.png');
    expect(movie.bannerUrl, 'http://m/b.gif');
    expect(movie.lowestPrice, 15);
    expect(movies.every((m) => m.nextOnSale(now) != null), isTrue);
    expect(catalog().movie('encerrado', now), isNull);
  });

  test('cities, cinemas of a city and the movies there', () {
    final c = catalog();
    expect(c.cities.map((x) => x.label), ['Rio de Janeiro – RJ', 'São Paulo – SP']);
    expect(c.cinemasIn(rj).map((p) => p.code), ['CINE-CENTRO']);
    expect(c.cinemasIn(const City('sao paulo', 'SP')).map((p) => p.code), ['CINE-DEMO']);
    expect(c.cinemasIn(null), hasLength(2));
    expect(c.movies(rj, now).map((m) => m.slug), ['o-ultimo-algoritmo']);
    expect(c.movies(sp, now).first.cinemas.map((p) => p.code), ['CINE-DEMO']);
    expect(City.fromKey(sp.key), sp);
    expect(City.fromKey(null), isNull);
    /*a cinema without an address is in no city*/
    expect(const City('São Paulo', 'SP').has(const Partner(id: 'x', code: 'X', name: 'X')), isFalse);
  });

  test('highlights: with a banner and a showtime on sale', () {
    expect(catalog().highlights(null, now).map((m) => m.slug), ['o-ultimo-algoritmo']);
    expect(catalog().highlights(rj, now), isEmpty);
  });

  test('price range of each ticket type of a cinema', () {
    final c = catalog();
    final demo = c.prices(partnerId, now);
    expect(demo.map((r) => '${r.label} ${r.min}-${r.max}'), ['Inteira 30.0-30.0', 'Meia-entrada estudante 15.0-15.0']);
    expect(c.prices(centroId, now).map((r) => r.label), ['Inteira', 'PCD']);
    expect(c.prices('none', now), isEmpty);
    /*only the showtimes on sale: a closed one does not count*/
    final closed = Catalog(const [
      cineDemo
    ], {
      partnerId: [
        showtime(
            id: '7',
            startsAt: now.subtract(const Duration(hours: 3)),
            endsAt: now.subtract(const Duration(hours: 1)),
            types: const [TicketType(code: 'VIP', label: 'VIP', price: 99)]),
      ],
    });
    expect(closed.prices(partnerId, now), isEmpty);
  });

  test('media kind by the extension of the URL (R7)', () {
    expect(mediaKindOf('http://m/banners/a.png'), MediaKind.image);
    expect(mediaKindOf('http://m/banners/a.webp?v=1'), MediaKind.image);
    expect(mediaKindOf('http://m/banners/a.GIF'), MediaKind.animation);
    expect(mediaKindOf('http://m/banners/a.webm'), MediaKind.video);
    expect(mediaKindOf('http://m/banners/a.mp4#t=1'), MediaKind.video);
  });

  test('20 per page, the page clamped to the existing ones (R9)', () {
    final all = List.generate(45, (i) => i);
    final second = PageOf.of(all, 2);
    expect(second.items.first, 20);
    expect(second.items, hasLength(20));
    expect(second.pages, 3);
    expect(PageOf.of(all, 9).items, [40, 41, 42, 43, 44]);
    expect(PageOf.of(all, 0).page, 1);
    expect(PageOf.of(List.generate(20, (i) => i), 1).paginated, isFalse);
    expect(PageOf.of(<int>[], 1).pages, 1);
    expect(PageOf.server([1, 2], 3, 41).pages, 3);
    expect(pageOf(Uri.parse('/cinemas?page=4')), 4);
    expect(pageOf(Uri.parse('/cinemas?page=x')), 1);
  });

  test('page numbers: first, last and the neighbors', () {
    expect(pageNumbers(1, 1), [1]);
    expect(pageNumbers(1, 3), [1, 2, 3]);
    expect(pageNumbers(5, 10), [1, null, 4, 5, 6, null, 10]);
    expect(pageNumbers(10, 10), [1, null, 9, 10]);
  });

  test('address in one line and the external map with it', () {
    expect(cineDemo.address!.full, 'Avenida Paulista, 1000 - Bela Vista, São Paulo - SP, 01310-100');
    final uri = CinemaScreen.directionsOf(cineDemo.address!);
    expect(uri.host, 'www.google.com');
    expect(uri.queryParameters['query'], cineDemo.address!.full);
  });

  test('partner and showtime from the JSON of the platform', () {
    final partner = Partner.fromJson({
      'id': centroId,
      'code': 'CINE-CENTRO',
      'name': 'Cine Demo Centro',
      'address': {
        'postalCode': '20050-008',
        'street': 'Rua da Carioca',
        'number': '50',
        'district': 'Centro',
        'city': 'Rio de Janeiro',
        'state': 'RJ'
      },
    });
    expect(partner.address!.city, 'Rio de Janeiro');
    expect(Partner.fromJson({'id': 'x', 'name': 'Sem endereço', 'address': null}).address, isNull);
    final s = Showtime.fromJson({
      'id': 7,
      'movieTitle': 'Cache Invalido',
      'startsAt': '2026-12-08T18:00:00',
      'price': 30,
      'posterUrl': 'http://m/p.png',
      'bannerUrl': null,
    }, centroId);
    expect(s.posterUrl, 'http://m/p.png');
    expect(s.bannerUrl, isNull);
    expect(s.movie, isNull);
  });

  test('movie sheet from the JSON: optional fields, blank items dropped (R14)', () {
    final s = Showtime.fromJson({
      'id': 8,
      'movieTitle': 'Cache Invalido',
      'startsAt': '2026-12-08T18:00:00',
      'price': 30,
      'movie': {
        'synopsis': ' Um detetive. ',
        'ageRating': '14',
        'genres': ['Suspense', ' ', 3],
        'releaseYear': 2026,
        'cast': null,
      },
    }, centroId);
    final movie = s.movie!;
    expect(movie.synopsis, 'Um detetive.');
    expect(movie.ageRating, '14');
    expect(movie.genres, ['Suspense']);
    expect(movie.cast, isEmpty);
    expect(movie.director, isNull);
    expect(movie.releaseYear, 2026);
  });

  test('the sheet of a movie joins the fields of its cinemas; the length is the longest showtime (R14)', () {
    final catalog = Catalog(const [
      cineDemo,
      cineCentro
    ], {
      partnerId: [
        showtime(
            id: '1',
            title: 'O Último Algoritmo',
            endsAt: now.add(const Duration(hours: 3)),
            movie: const MovieDetails(synopsis: 'Sinopse do Demo.', genres: ['Drama'])),
      ],
      centroId: [
        showtime(
            id: '9',
            title: 'O Ultimo Algoritmo',
            partner: centroId,
            startsAt: now.add(const Duration(hours: 2)),
            endsAt: now.add(const Duration(hours: 4, minutes: 5)),
            movie: const MovieDetails(synopsis: 'Outra.', ageRating: '12', director: 'Helena Vasconcelos')),
      ],
    });
    final movie = catalog.movie('o-ultimo-algoritmo', now)!;
    expect(movie.details!.synopsis, 'Sinopse do Demo.');
    expect(movie.details!.ageRating, '12');
    expect(movie.details!.director, 'Helena Vasconcelos');
    expect(movie.details!.genres, ['Drama']);
    expect(movie.duration, const Duration(hours: 2, minutes: 5));

    final plain = Catalog(const [
      cineDemo
    ], {
      partnerId: [showtime(title: 'Sem Ficha')]
    }).movie('sem-ficha', now)!;
    expect(plain.details, isNull);
    expect(plain.duration, isNull);
  });
}
