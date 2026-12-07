import 'package:cinegate_app/app.dart';
import 'package:cinegate_app/app_services.dart';
import 'package:cinegate_app/config/app_config.dart';
import 'package:cinegate_app/domain/storefront.dart';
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
          showtime(id: '9', title: 'O Ultimo Algoritmo', partner: centroId, startsAt: now.add(const Duration(hours: 3))),
        ],
      };
    store = MemoryTokenStore();
    session = Session(
        config: config,
        store: store,
        httpClient: MockClient((r) async => http.Response('{"access_token":"c-1","refresh_token":"r-1"}', 200)));
    city = CityChoice();
  });

  Future<void> open(WidgetTester tester, String location, {Size size = const Size(1400, 1800), bool loggedIn = false}) async {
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
    expect(find.text('Preços'), findsOneWidget);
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

  testWidgets('prices by cinema and the VIP block', (tester) async {
    await open(tester, '/prices');
    expect(find.byKey(const ValueKey('vip')), findsOneWidget);
    expect(find.text('Clientes VIP'), findsOneWidget);
    expect(find.text('Meia-entrada estudante'), findsNWidgets(2));
    expect(find.textContaining('15,00'), findsNWidgets(2));
  });

  testWidgets('more than 20 movies: 20 per page, the page in the URL', (tester) async {
    api.showtimesByPartner = {
      partnerId: [for (var i = 0; i < 25; i++) showtime(id: '$i', title: 'Filme ${i.toString().padLeft(2, '0')}', startsAt: now.add(Duration(minutes: 30 + i)))],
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

  testWidgets('no highlight: the platform banner keeps the space', (tester) async {
    api.showtimesByPartner = {partnerId: [showtime(id: '1', title: 'Sem Banner')], centroId: []};
    await open(tester, '/');
    expect(find.byKey(const ValueKey('default-banner')), findsOneWidget);
    expect(find.text('Seu ingresso, na hora'), findsOneWidget);
  });
}
