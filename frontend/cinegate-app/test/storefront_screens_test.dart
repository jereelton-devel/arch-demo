import 'package:cinegate_app/app.dart';
import 'package:cinegate_app/app_services.dart';
import 'package:cinegate_app/config/app_config.dart';
import 'package:cinegate_app/domain/storefront.dart';
import 'package:cinegate_app/models/catalog.dart';
import 'package:cinegate_app/router.dart';
import 'package:cinegate_app/session/city_choice.dart';
import 'package:cinegate_app/session/session.dart';
import 'package:cinegate_app/session/token_store.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_api.dart';
import 'fixtures.dart';

const config = AppConfig(apiBaseUrl: 'http://router', accessCode: 'APP-WEB', clientId: 'app', clientSecret: 's');

/// Showcase of the app (spec 036): menu, city, movies, cinemas, cities, prices, banner and pagination.
void main() {
  late FakeApi api;
  late MemoryTokenStore store;
  late Session session;
  late CityChoice city;
  late GoRouter router;

  setUpAll(() => initializeDateFormatting('pt_BR'));

  setUp(() {
    SharedPreferences.setMockInitialValues({});
    api = FakeApi()
      ..partnerList = const [cineDemo, cineCentro]
      ..showtimesByPartner = {
        partnerId: [
          showtime(id: '1', title: 'O Último Algoritmo', bannerUrl: 'http://media/banners/o-ultimo-algoritmo.png'),
          showtime(id: '2', title: 'Cache Inválido', startsAt: now.add(const Duration(hours: 2))),
        ],
        centroId: [
          showtime(
              id: '9', title: 'O Ultimo Algoritmo', partner: centroId, startsAt: now.add(const Duration(hours: 3))),
        ],
      };
    store = MemoryTokenStore();
    session = Session(
        config: config,
        store: store,
        httpClient: MockClient((r) async => http.Response('{"access_token":"c-1","refresh_token":"r-1"}', 200)));
    city = CityChoice();
  });

  Future<void> open(WidgetTester tester, String location,
      {Size size = const Size(1400, 1800), bool loggedIn = false}) async {
    tester.view.physicalSize = size;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    if (loggedIn) {
      store.values.addAll({'access': 'c-1', 'refresh': 'r-1', 'email': 'maria@example.com'});
      await session.restore();
    }
    await city.restore();
    final services = AppServices(api: api, session: session, city: city, clock: () => now);
    router = buildRouter(session, initialLocation: location);
    await tester.pumpWidget(CineGateApp(services: services, router: router));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
  }

  Future<void> settle(WidgetTester tester) async {
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    await tester.pump(const Duration(milliseconds: 600));
  }

  testWidgets('home: menu, banner of the highlights and one card per movie', (tester) async {
    final semantics = tester.ensureSemantics();
    await open(tester, '/');

    for (final path in ['/', '/cinemas', '/cities', '/prices']) {
      expect(find.byKey(ValueKey('nav-$path')), findsOneWidget);
    }
    expect(
        find.descendant(of: find.byKey(const ValueKey('nav-/prices')), matching: find.text('Preços')), findsOneWidget);
    /*the same movie in two cinemas: one card*/
    expect(find.byKey(const ValueKey('movie-o-ultimo-algoritmo')), findsOneWidget);
    expect(find.byKey(const ValueKey('movie-cache-invalido')), findsOneWidget);
    expect(find.text('2 cinemas'), findsOneWidget);
    /*banner with the highlight and the poster placeholder (no posterUrl)*/
    expect(find.byKey(const ValueKey('banner-o-ultimo-algoritmo')), findsOneWidget);
    expect(find.bySemanticsLabel(RegExp('Cartaz de Cache Inválido')), findsOneWidget);
    /*two cities: the invitation to choose*/
    expect(find.byKey(const ValueKey('city-invite')), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('banner-o-ultimo-algoritmo')));
    await settle(tester);
    expect(router.state.uri.path, '/movies/o-ultimo-algoritmo');
    semantics.dispose();
  });

  testWidgets('movie page: the cinemas of the chosen city first, then the other cities', (tester) async {
    await city.choose(const City('Rio de Janeiro', 'RJ'));
    await open(tester, '/movies/o-ultimo-algoritmo');

    expect(find.text('Escolha o cinema e o horário'), findsOneWidget);
    expect(find.text('Cine Demo Centro'), findsOneWidget);
    expect(find.text('Centro, Rio de Janeiro – RJ'), findsOneWidget);
    expect(find.text('Em outras cidades'), findsOneWidget);
    expect(tester.getTopLeft(find.text('Cine Demo Centro')).dy, lessThan(tester.getTopLeft(find.text('Cine Demo')).dy));

    await tester.tap(find.byKey(const ValueKey('showtime-9')));
    await settle(tester);
    expect(router.state.uri.path, '/partners/$centroId/showtimes/9');
  });

  testWidgets('movie page: the movie sheet sent by the partner (R14)', (tester) async {
    final semantics = tester.ensureSemantics();
    final synopsis =
        List.filled(30, 'Uma inteligência artificial esquecida encontra a última linha de código.').join(' ');
    api.showtimesByPartner = {
      partnerId: [
        showtime(
          id: '1',
          title: 'O Último Algoritmo',
          endsAt: now.add(const Duration(hours: 3, minutes: 5)),
          movie: MovieDetails(
            originalTitle: 'The Last Algorithm',
            synopsis: synopsis,
            ageRating: '12',
            contentDescriptors: const ['Violência', 'Linguagem imprópria'],
            genres: const ['Ficção científica', 'Drama'],
            director: 'Helena Vasconcelos',
            cast: const ['Rafael Monteiro', 'Lúcia Andrade'],
            country: 'Brasil',
            releaseYear: 2026,
            distributor: 'Distribuidora Demo',
            trailerUrl: 'http://media/trailers/o-ultimo-algoritmo.html',
          ),
        ),
      ],
      centroId: [],
    };
    await open(tester, '/movies/o-ultimo-algoritmo');

    expect(find.text('Título original: The Last Algorithm'), findsOneWidget);
    expect(find.byKey(const ValueKey('age-rating-12')), findsOneWidget);
    expect(find.bySemanticsLabel(RegExp('Não recomendado para menores de 12 anos')), findsOneWidget);
    expect(find.text('Ficção científica, Drama  ·  2h 05min  ·  2026  ·  Brasil'), findsOneWidget);
    expect(find.text('Violência, Linguagem imprópria'), findsOneWidget);
    expect(find.text('Sinopse'), findsOneWidget);
    expect(find.textContaining('Helena Vasconcelos'), findsOneWidget);
    expect(find.textContaining('Rafael Monteiro, Lúcia Andrade'), findsOneWidget);
    expect(find.textContaining('Distribuidora Demo'), findsOneWidget);
    expect(find.byKey(const ValueKey('movie-trailer')), findsOneWidget);

    /*long synopsis: cut, then opened*/
    expect(tester.widget<Text>(find.byKey(const ValueKey('movie-synopsis'))).maxLines, 4);
    await tester.ensureVisible(find.byKey(const ValueKey('movie-synopsis-toggle')));
    await tester.tap(find.byKey(const ValueKey('movie-synopsis-toggle')));
    await settle(tester);
    expect(tester.widget<Text>(find.byKey(const ValueKey('movie-synopsis'))).maxLines, isNull);
    expect(find.text('Ler menos'), findsOneWidget);
    semantics.dispose();
  });

  testWidgets('movie page: "Comprar" right below the time, date and price of each showtime opens the seats',
      (tester) async {
    await open(tester, '/movies/o-ultimo-algoritmo');
    for (final id in ['1', '9']) {
      final buy = find.byKey(ValueKey('buy-$id'));
      expect(find.descendant(of: find.byKey(ValueKey('showtime-$id')), matching: buy), findsOneWidget);
      final price =
          find.descendant(of: find.byKey(ValueKey('showtime-$id')), matching: find.textContaining('a partir de'));
      expect(tester.getTopLeft(buy).dy, greaterThan(tester.getBottomLeft(price).dy));
    }

    await tester.tap(find.byKey(const ValueKey('buy-9')));
    await settle(tester);
    expect(router.routerDelegate.currentConfiguration.uri.path, '/partners/$centroId/showtimes/9');
  });

  testWidgets('movie page: only the showtimes that can still be bought, cinemas without one are left out',
      (tester) async {
    api.showtimesByPartner = {
      partnerId: [
        showtime(
            id: '1',
            title: 'Fim de Sessão',
            startsAt: now.subtract(const Duration(hours: 2)),
            endsAt: now.add(const Duration(minutes: 10))),
        showtime(id: '2', title: 'Fim de Sessão'),
      ],
      centroId: [
        showtime(
            id: '9',
            title: 'Fim de Sessão',
            partner: centroId,
            startsAt: now.subtract(const Duration(hours: 3)),
            endsAt: now.subtract(const Duration(hours: 1))),
      ],
    };
    await open(tester, '/movies/fim-de-sessao');
    expect(find.byKey(const ValueKey('showtime-1')), findsNothing);
    expect(find.byKey(const ValueKey('buy-2')), findsOneWidget);
    expect(find.byKey(const ValueKey('cinema-$partnerId')), findsOneWidget);
    expect(find.byKey(const ValueKey('cinema-$centroId')), findsNothing);
    expect(find.text('Vendas encerradas'), findsNothing);
  });

  testWidgets('home and movie page: a movie with every showtime closed is out of the showcase', (tester) async {
    api.showtimesByPartner = {
      partnerId: [
        showtime(id: '1', title: 'Em Cartaz'),
        showtime(
            id: '2',
            title: 'Já Passou',
            startsAt: now.subtract(const Duration(hours: 3)),
            endsAt: now.subtract(const Duration(hours: 1))),
      ],
      centroId: [],
    };
    await open(tester, '/');
    expect(find.byKey(const ValueKey('movie-em-cartaz')), findsOneWidget);
    expect(find.byKey(const ValueKey('movie-ja-passou')), findsNothing);

    await open(tester, '/movies/ja-passou');
    expect(find.text('Filme não encontrado ou fora de cartaz.'), findsOneWidget);
  });

  void withSheet() => api.showtimesByPartner = {
        partnerId: [
          showtime(
            id: '1',
            title: 'O Último Algoritmo',
            movie: const MovieDetails(synopsis: 'Uma IA esquecida.', director: 'Helena Vasconcelos'),
          ),
        ],
        centroId: [],
      };

  testWidgets('movie page on a desktop: the synopsis floats to the right of the movie', (tester) async {
    withSheet();
    await open(tester, '/movies/o-ultimo-algoritmo', size: const Size(1400, 1200));
    final title = find.text('O Último Algoritmo');
    final about = find.byKey(const ValueKey('movie-about'));
    expect(tester.getTopLeft(about).dx, greaterThan(tester.getTopRight(title).dx));
    expect(tester.getTopLeft(about).dy, lessThan(tester.getBottomLeft(title).dy));
  });

  testWidgets('movie page on a phone: the synopsis below the movie', (tester) async {
    withSheet();
    await open(tester, '/movies/o-ultimo-algoritmo', size: const Size(400, 1600));
    final about = find.byKey(const ValueKey('movie-about'));
    expect(tester.getTopLeft(about).dy, greaterThan(tester.getBottomLeft(find.text('1 cinema')).dy));
    expect(tester.getTopLeft(about).dx, lessThan(50));
  });

  testWidgets('movie page without a sheet: only what exists, no empty block (R14)', (tester) async {
    await open(tester, '/movies/cache-invalido');
    expect(find.text('Cache Inválido'), findsWidgets);
    expect(find.byKey(const ValueKey('movie-about')), findsNothing);
    expect(find.byKey(const ValueKey('movie-trailer')), findsNothing);
    expect(find.text('Sinopse'), findsNothing);
  });

  testWidgets('choosing a city in Cidades filters Em cartaz and is kept', (tester) async {
    await open(tester, '/cities');
    expect(find.text('Rio de Janeiro – RJ'), findsOneWidget);
    expect(find.text('São Paulo – SP'), findsOneWidget);

    await tester.tap(find.text('Rio de Janeiro – RJ'));
    await settle(tester);

    expect(router.state.uri.path, '/');
    expect(find.byKey(const ValueKey('movie-cache-invalido')), findsNothing);
    expect(find.byKey(const ValueKey('movie-o-ultimo-algoritmo')), findsOneWidget);
    expect(find.byKey(const ValueKey('city-invite')), findsNothing);
    final prefs = await SharedPreferences.getInstance();
    expect(prefs.getString('cinegate.city'), 'RJ|Rio de Janeiro');
  });

  testWidgets('cinemas with the address, and the cinema page with directions', (tester) async {
    await open(tester, '/cinemas');
    expect(find.textContaining('Avenida Paulista, 1000 - Bela Vista, São Paulo - SP, 01310-100'), findsOneWidget);
    expect(find.textContaining('2 sessões'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('cinema-$partnerId')));
    await settle(tester);
    expect(router.state.uri.path, '/cinemas/$partnerId');
    expect(find.byKey(const ValueKey('directions')), findsOneWidget);
    expect(find.text('O Último Algoritmo'), findsOneWidget);
    expect(find.text('Cache Inválido'), findsOneWidget);
  });

  testWidgets('cinema page: only the showtimes that can still be bought (closed or over are hidden)', (tester) async {
    api.showtimesByPartner = {
      partnerId: [
        showtime(id: '1', title: 'Ainda Hoje'),
        showtime(
            id: '2',
            title: 'Ainda Hoje',
            startsAt: now.subtract(const Duration(minutes: 20)),
            endsAt: now.add(const Duration(minutes: 90))),
        showtime(
            id: '3',
            title: 'Ainda Hoje',
            startsAt: now.subtract(const Duration(hours: 2)),
            endsAt: now.add(const Duration(minutes: 10))),
        showtime(
            id: '4',
            title: 'Já Passou',
            startsAt: now.subtract(const Duration(hours: 3)),
            endsAt: now.subtract(const Duration(hours: 1))),
      ],
      centroId: [],
    };
    await open(tester, '/cinemas');
    expect(find.textContaining('2 sessões'), findsOneWidget);

    await open(tester, '/cinemas/$partnerId');
    expect(find.byKey(const ValueKey('showtime-1')), findsOneWidget);
    expect(find.byKey(const ValueKey('showtime-2')), findsOneWidget);
    expect(find.byKey(const ValueKey('showtime-3')), findsNothing);
    expect(find.byKey(const ValueKey('showtime-4')), findsNothing);
    expect(find.text('Já Passou'), findsNothing);
    expect(find.text('Vendas encerradas'), findsNothing);
  });

  testWidgets('cinema page with every showtime closed: the empty notice', (tester) async {
    api.showtimesByPartner = {
      partnerId: [
        showtime(
            id: '4',
            title: 'Já Passou',
            startsAt: now.subtract(const Duration(hours: 3)),
            endsAt: now.subtract(const Duration(hours: 1))),
      ],
      centroId: [],
    };
    await open(tester, '/cinemas/$partnerId');
    expect(find.text('Já Passou'), findsNothing);
    expect(find.text('Nenhuma sessão disponível neste cinema.'), findsOneWidget);
  });

  testWidgets('prices by cinema and the VIP block', (tester) async {
    await open(tester, '/prices');
    expect(find.byKey(const ValueKey('vip')), findsOneWidget);
    expect(find.text('Clientes VIP'), findsOneWidget);
    expect(find.text('Meia-entrada estudante'), findsNWidgets(2));
    expect(find.textContaining('15,00'), findsNWidgets(2));
  });

  testWidgets('more than 20 movies: 20 per page, the page in the URL', (tester) async {
    api.showtimesByPartner = {
      partnerId: [
        for (var i = 0; i < 25; i++)
          showtime(
              id: '$i', title: 'Filme ${i.toString().padLeft(2, '0')}', startsAt: now.add(Duration(minutes: 30 + i)))
      ],
      centroId: [],
    };
    await open(tester, '/');
    expect(find.byKey(const ValueKey('movie-filme-00')), findsOneWidget);
    expect(find.byKey(const ValueKey('movie-filme-20')), findsNothing);

    await tester.ensureVisible(find.byKey(const ValueKey('page-2')));
    await tester.tap(find.byKey(const ValueKey('page-2')));
    await settle(tester);

    expect(router.state.uri.toString(), '/?page=2');
    expect(find.byKey(const ValueKey('movie-filme-20')), findsOneWidget);
    expect(find.byKey(const ValueKey('movie-filme-00')), findsNothing);
    /*the new page starts at the top*/
    expect(tester.state<ScrollableState>(find.byType(Scrollable).first).position.pixels, 0);

    /*back to the first page by its number and by "Anterior" (the page leaves the URL)*/
    Future<void> tapPage(String key) async {
      await tester.ensureVisible(find.byKey(ValueKey(key)));
      await tester.tap(find.byKey(ValueKey(key)));
      await settle(tester);
    }

    await tapPage('page-1');
    expect(router.state.uri.toString(), '/');
    expect(find.byKey(const ValueKey('movie-filme-00')), findsOneWidget);
    await tapPage('page-next');
    expect(router.state.uri.toString(), '/?page=2');
    await tapPage('page-previous');
    expect(router.state.uri.toString(), '/');
    expect(find.byKey(const ValueKey('movie-filme-00')), findsOneWidget);
  });

  testWidgets('up to 20 items: no pagination', (tester) async {
    await open(tester, '/');
    expect(find.byKey(const ValueKey('page-next')), findsNothing);
  });

  testWidgets('my orders page by page from the platform', (tester) async {
    api.orderTotal = 45;
    await open(tester, '/orders?page=2', loggedIn: true);

    expect(api.orderPages, [2]);
    expect(find.byKey(const ValueKey('page-3')), findsOneWidget);
    await tester.ensureVisible(find.byKey(const ValueKey('page-next')));
    await tester.tap(find.byKey(const ValueKey('page-next')));
    await settle(tester);
    expect(api.orderPages, [2, 3]);

    await tester.ensureVisible(find.byKey(const ValueKey('page-previous')));
    await tester.tap(find.byKey(const ValueKey('page-previous')));
    await settle(tester);
    expect(api.orderPages, [2, 3, 2]);
    await tester.ensureVisible(find.byKey(const ValueKey('page-1')));
    await tester.tap(find.byKey(const ValueKey('page-1')));
    await settle(tester);
    expect(router.state.uri.toString(), '/orders');
    expect(api.orderPages, [2, 3, 2, 1]);
  });

  testWidgets('on a phone the menu is a side menu', (tester) async {
    await open(tester, '/', size: const Size(400, 900));
    expect(find.byKey(const ValueKey('nav-/cinemas')), findsNothing);

    await tester.tap(find.byKey(const ValueKey('menu')));
    await settle(tester);
    await tester.tap(find.byKey(const ValueKey('drawer-/cinemas')));
    await settle(tester);
    expect(router.state.uri.path, '/cinemas');
  });

  testWidgets('footer: menu, account links, terms of use and the demonstration notice', (tester) async {
    api.showtimesByPartner = {
      partnerId: [showtime(id: '1', title: 'Curto')],
      centroId: []
    };
    await open(tester, '/cinemas', size: const Size(1400, 2400));
    final footer = find.byKey(const ValueKey('app-footer'));
    Finder inFooter(String text) => find.descendant(of: footer, matching: find.text(text));
    expect(footer, findsOneWidget);
    /*short page: the footer at the bottom of the screen*/
    expect(tester.getBottomLeft(footer).dy, 2400);
    for (final text in ['Em cartaz', 'Cinemas', 'Cidades', 'Preços', 'Entrar', 'Criar conta', 'Termo de uso']) {
      expect(inFooter(text), findsOneWidget, reason: text);
    }
    expect(find.textContaining('Plataforma demonstrativa'), findsOneWidget);

    await tester.tap(inFooter('Termo de uso'));
    await settle(tester);
    expect(find.text('Texto.'), findsOneWidget);
    await tester.tap(find.text('Fechar'));
    await settle(tester);

    await tester.tap(inFooter('Cidades'));
    await settle(tester);
    expect(router.state.uri.path, '/cities');
  });

  testWidgets('footer of a logged-in customer: orders and profile', (tester) async {
    await open(tester, '/cities', size: const Size(1400, 2400), loggedIn: true);
    final footer = find.byKey(const ValueKey('app-footer'));
    expect(find.descendant(of: footer, matching: find.text('Meus pedidos')), findsOneWidget);
    expect(find.descendant(of: footer, matching: find.text('Perfil')), findsOneWidget);
    expect(find.descendant(of: footer, matching: find.text('Entrar')), findsNothing);
  });

  testWidgets('no highlight: the platform banner keeps the space', (tester) async {
    api.showtimesByPartner = {
      partnerId: [showtime(id: '1', title: 'Sem Banner')],
      centroId: []
    };
    await open(tester, '/');
    expect(find.byKey(const ValueKey('default-banner')), findsOneWidget);
    expect(find.text('Seu ingresso, na hora'), findsOneWidget);
  });
}
