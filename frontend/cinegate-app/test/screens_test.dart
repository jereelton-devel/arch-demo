import 'package:cinegate_app/api/api_error.dart';
import 'package:cinegate_app/app.dart';
import 'package:cinegate_app/app_services.dart';
import 'package:cinegate_app/config/app_config.dart';
import 'package:cinegate_app/router.dart';
import 'package:cinegate_app/session/session.dart';
import 'package:cinegate_app/session/token_store.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'fake_api.dart';
import 'fixtures.dart';

const config = AppConfig(apiBaseUrl: 'http://router', accessCode: 'APP-WEB', clientId: 'app', clientSecret: 's');

void main() {
  late FakeApi api;
  late MemoryTokenStore store;
  late Session session;
  http.Response Function(http.Request) tokenAnswer = (_) => http.Response('{"access_token":"c-1"}', 200);

  setUpAll(() => initializeDateFormatting('pt_BR'));

  setUp(() {
    SharedPreferences.setMockInitialValues({});
    api = FakeApi();
    store = MemoryTokenStore();
    tokenAnswer = (_) => http.Response('{"access_token":"c-1","refresh_token":"r-1"}', 200);
    session = Session(config: config, store: store, httpClient: MockClient((r) async => tokenAnswer(r)));
  });

  Future<void> open(WidgetTester tester, String location, {bool loggedIn = false}) async {
    tester.view.physicalSize = const Size(1400, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    if (loggedIn) {
      store.values.addAll({'access': 'c-1', 'refresh': 'r-1', 'email': 'maria@example.com'});
      await session.restore();
    }
    final services = AppServices(api: api, session: session, clock: () => now);
    await tester.pumpWidget(CineGateApp(services: services, router: buildRouter(session, initialLocation: location)));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
  }

  testWidgets('movie page lists the showtimes on sale with the late sale badge; a closed one only by its link',
      (tester) async {
    api.showtimeList = [
      showtime(id: '1', title: 'Filme'),
      showtime(
          id: '2',
          title: 'Filme',
          startsAt: now.subtract(const Duration(minutes: 25)),
          endsAt: now.add(const Duration(minutes: 95))),
      showtime(
          id: '3',
          title: 'Filme',
          startsAt: now.subtract(const Duration(minutes: 90)),
          endsAt: now.add(const Duration(minutes: 30))),
    ];
    await open(tester, '/movies/filme');

    expect(find.text('Cine Demo'), findsOneWidget);
    expect(find.text('Começou há 25 min'), findsOneWidget);
    expect(find.text('Vendas encerradas'), findsNothing);
    expect(find.byKey(const ValueKey('showtime-3')), findsNothing);
    expect(find.textContaining('a partir de'), findsNWidgets(2));

    /*the direct link of a closed showtime (an old e-mail or order) still tells why it cannot be bought*/
    await open(tester, '/partners/$partnerId/showtimes/3');
    expect(find.text('Vendas encerradas'), findsOneWidget);
  });

  testWidgets('reserving without login leads to the login and back', (tester) async {
    await open(tester, '/partners/$partnerId/showtimes/1');

    await tester.tap(find.byKey(const ValueKey('seat-A1')));
    await tester.pump();
    expect(find.text('1 lugar selecionado'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('reserve')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.byKey(const ValueKey('login-email')), findsOneWidget);
    expect(api.lastReserve, isEmpty);

    /*after the login, back to the showtime with the same seat chosen*/
    await tester.enterText(find.byKey(const ValueKey('login-email')), 'maria@example.com');
    await tester.enterText(find.byKey(const ValueKey('login-password')), 'secret123');
    await tester.tap(find.byKey(const ValueKey('login-submit')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    await tester.pump(const Duration(seconds: 1));
    expect(find.text('1 lugar selecionado'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('reserve')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(api.lastReserve['seats'], ['A1']);
  });

  testWidgets('late sale asks for the acceptance before reserving (spec 033)', (tester) async {
    api.showtimeList = [
      showtime(startsAt: now.subtract(const Duration(minutes: 20)), endsAt: now.add(const Duration(minutes: 100)))
    ];
    await open(tester, '/partners/$partnerId/showtimes/1', loggedIn: true);

    await tester.tap(find.byKey(const ValueKey('seat-B2')));
    await tester.tap(find.byKey(const ValueKey('seat-A3')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('reserve')));
    await tester.pump();
    expect(find.text('O filme já começou'), findsOneWidget);
    final confirm = find.byKey(const ValueKey('late-confirm'));
    expect(tester.widget<FilledButton>(confirm).onPressed, isNull);

    await tester.tap(find.byKey(const ValueKey('late-accept')));
    await tester.pump();
    await tester.tap(confirm);
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(api.lastReserve['lateEntryAccepted'], isTrue);
    expect(api.lastReserve['seats'], ['A3', 'B2']);
    expect(find.text('Tipos de ingresso'), findsOneWidget);
  });

  testWidgets('a refused reservation shows the reason and reloads the room', (tester) async {
    api.reserveError = const ApiError(status: 409, code: 5027);
    api.showtimeList = [
      showtime(startsAt: now.subtract(const Duration(minutes: 20)), endsAt: now.add(const Duration(minutes: 100)))
    ];
    await open(tester, '/partners/$partnerId/showtimes/1', loggedIn: true);
    await tester.tap(find.byKey(const ValueKey('seat-A1')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('reserve')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('late-accept')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('late-confirm')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.textContaining('a sala não tem lugares livres suficientes'), findsOneWidget);
    expect(find.text('Nenhum lugar selecionado'), findsOneWidget);
  });

  testWidgets('ticket types, confirmation and PIX payment', (tester) async {
    await open(tester, '/orders/$orderId', loggedIn: true);

    expect(find.text('Reserva garantida por 10:00'), findsOneWidget);
    expect(find.textContaining('60,00'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('confirm-order')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(api.calls, contains('confirm'));
    expect(find.text('Pagamento'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('pay')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(api.lastPay, {'method': 'PIX', 'lateEntryAccepted': false});
    expect(find.text('Pague com PIX'), findsOneWidget);
    expect(find.text('PIX-PARTNER-SIM|c-1|45.00'), findsOneWidget);
    expect(find.text('Aguardando a confirmação do cinema…'), findsOneWidget);
  });

  testWidgets('debit card opens the checkout of the cinema (spec 043)', (tester) async {
    api.current = orderOf(status: 'CONFIRMED');
    await open(tester, '/orders/$orderId', loggedIn: true);

    expect(find.text('Cartão de débito'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('method-DEBIT_CARD')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('pay')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(api.lastPay, {'method': 'DEBIT_CARD', 'lateEntryAccepted': false});
    expect(find.text('Pague no débito'), findsOneWidget);
    expect(find.byKey(const ValueKey('open-checkout')), findsOneWidget);
    expect(find.text('Pague com PIX'), findsNothing);
  });

  testWidgets('paying after the start asks for the late entry (spec 033, D5)', (tester) async {
    api.current = orderOf(status: 'CONFIRMED');
    api.payErrors = [lateEntryRequired];
    await open(tester, '/orders/$orderId', loggedIn: true);

    await tester.tap(find.byKey(const ValueKey('method-CREDIT_CARD')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('pay')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(find.text('O filme já começou'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('late-accept')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('late-confirm')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(api.calls.where((c) => c.startsWith('pay')), ['pay:CREDIT_CARD:false', 'pay:CREDIT_CARD:true']);
  });

  testWidgets('paid order: tickets and cancellation with a reason within 15 min (spec 033)', (tester) async {
    api.current = orderOf(status: 'PAID', extra: {
      'paidConfirmedAt': '2026-12-08T17:55:00',
      'invoiceNumber': 'NFP-1A2B3C4D',
      'ticketsSent': true,
    });
    await open(tester, '/orders/$orderId', loggedIn: true);

    expect(find.text('Compra confirmada!'), findsOneWidget);
    expect(find.text('Código TK-AAAA1111'), findsOneWidget);
    expect(find.text('Nota fiscal do cinema: NFP-1A2B3C4D'), findsOneWidget);
    expect(find.text('Você pode cancelar por mais 10:00'), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('cancel-paid')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('cancel-reason')));
    await tester.pump();
    await tester.tap(find.text('Outro').last);
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('cancel-paid-confirm')));
    await tester.pump();
    expect(find.text('Conte o motivo no comentário.'), findsOneWidget);
    expect(api.lastCancel, isEmpty);

    await tester.enterText(find.byKey(const ValueKey('cancel-comment')), 'Não posso ir');
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('cancel-paid-confirm')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(api.lastCancel, {'reason': 'OTHER', 'comment': 'Não posso ir'});
    expect(find.text('Estornado'), findsWidgets);
    expect(find.text('Estorno pedido ao cinema; aguardando a confirmação.'), findsOneWidget);
  });

  testWidgets('no cancel button after the 15 minutes', (tester) async {
    api.current = orderOf(status: 'PAID', extra: {'paidConfirmedAt': '2026-12-08T17:44:00'});
    await open(tester, '/orders/$orderId', loggedIn: true);

    expect(find.byKey(const ValueKey('cancel-paid')), findsNothing);
  });

  testWidgets('orders and profile ask for the login', (tester) async {
    await open(tester, '/orders');
    expect(find.byKey(const ValueKey('login-email')), findsOneWidget);
  });

  testWidgets('login errors of the password grant', (tester) async {
    tokenAnswer = (_) => http.Response('{"error":"invalid_grant","error_description":"account not verified"}', 400);
    await open(tester, '/login');

    await tester.enterText(find.byKey(const ValueKey('login-email')), 'maria@example.com');
    await tester.enterText(find.byKey(const ValueKey('login-password')), 'secret123');
    await tester.tap(find.byKey(const ValueKey('login-submit')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.textContaining('Confirme seu e-mail'), findsOneWidget);
    await tester.tap(find.text('Reenviar o e-mail de confirmação'));
    await tester.pump();
    expect(api.calls, contains('resend:maria@example.com'));
  });

  testWidgets('sign-up validates the form and requires the terms', (tester) async {
    await open(tester, '/sign-up');

    await tester.enterText(find.byKey(const ValueKey('signup-name')), 'Maria Silva');
    await tester.enterText(find.byKey(const ValueKey('signup-email')), 'maria@example.com');
    await tester.enterText(find.byKey(const ValueKey('signup-password')), 'secret123');
    await tester.enterText(find.byKey(const ValueKey('signup-cpf')), '52998224726');
    await tester.enterText(find.byKey(const ValueKey('signup-postal-code')), '01001-000');
    await tester.pump();
    expect(find.text('Praça da Sé · Sé · São Paulo/SP'), findsOneWidget);
    expect(api.calls, contains('address:01001000'));
    await tester.enterText(find.byKey(const ValueKey('signup-number')), '100');
    await tester.ensureVisible(find.byKey(const ValueKey('signup-submit')));
    await tester.tap(find.byKey(const ValueKey('signup-submit')));
    await tester.pump();
    expect(find.text('CPF inválido.'), findsOneWidget);
    expect(find.text('Aceite os termos para continuar.'), findsOneWidget);

    await tester.enterText(find.byKey(const ValueKey('signup-cpf')), '52998224725');
    await tester.ensureVisible(find.byKey(const ValueKey('signup-terms')));
    await tester.tap(find.byKey(const ValueKey('signup-terms')));
    await tester.ensureVisible(find.byKey(const ValueKey('signup-submit')));
    await tester.tap(find.byKey(const ValueKey('signup-submit')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));

    expect(api.lastSignUp!.document, '52998224725');
    expect(api.lastSignUp!.postalCode, '01001000');
    expect(api.lastSignUp!.acceptedTermsVersion, '1.3');
    expect(find.text('Confira seu e-mail'), findsOneWidget);
  });

  testWidgets('verification link confirms the e-mail', (tester) async {
    await open(tester, '/account/verify?token=abc');
    await tester.pump(const Duration(milliseconds: 100));

    expect(api.calls, contains('verify:abc'));
    expect(find.text('E-mail confirmado! Agora é só entrar.'), findsOneWidget);
  });

  testWidgets('used verification link shows the reason', (tester) async {
    api.verifyError = const ApiError(status: 400, code: 2005);
    await open(tester, '/account/verify?token=used');
    await tester.pump(const Duration(milliseconds: 100));

    expect(find.textContaining('inválido, expirado ou já usado'), findsOneWidget);
  });

  testWidgets('expired short link screen leads to the login or the home (spec 041)', (tester) async {
    await open(tester, '/link-expired');

    expect(find.text('Link expirado'), findsOneWidget);
    expect(find.textContaining('expirou ou não é válido'), findsOneWidget);
    expect(find.textContaining('peça um novo e-mail de confirmação'), findsOneWidget);
    await tester.tap(find.text('Ir para o início'));
    await tester.pumpAndSettle();
    expect(find.text('Link expirado'), findsNothing);
  });

  /* ---------- spec 017: account self-service ---------- */

  Future<void> settle(WidgetTester tester) async {
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
  }

  testWidgets('forgot password from the login answers the same for any e-mail (spec 017)', (tester) async {
    await open(tester, '/login');
    await tester.enterText(find.byKey(const ValueKey('login-email')), 'maria@example.com');
    await tester.tap(find.byKey(const ValueKey('login-forgot')));
    await settle(tester);

    expect(find.text('Recuperar a senha'), findsOneWidget);
    await tester.tap(find.byKey(const ValueKey('forgot-submit')));
    await settle(tester);

    expect(api.calls, contains('forgot:maria@example.com'));
    expect(find.byKey(const ValueKey('forgot-sent')), findsOneWidget);
    expect(find.textContaining('Se houver uma conta'), findsOneWidget);
  });

  testWidgets('reset link asks only the new password, twice (spec 017)', (tester) async {
    await open(tester, '/account/reset-password?token=tok-1');
    expect(find.byKey(const ValueKey('reset-code')), findsNothing);

    await tester.enterText(find.byKey(const ValueKey('reset-password')), 'newSecret456');
    await tester.enterText(find.byKey(const ValueKey('reset-repeat')), 'otherSecret456');
    await tester.tap(find.byKey(const ValueKey('reset-submit')));
    await settle(tester);
    expect(find.text('As senhas não conferem.'), findsOneWidget);
    expect(api.calls.where((c) => c.startsWith('reset:')), isEmpty);

    await tester.enterText(find.byKey(const ValueKey('reset-repeat')), 'newSecret456');
    await tester.tap(find.byKey(const ValueKey('reset-submit')));
    await settle(tester);
    expect(api.calls, contains('reset:tok-1:newSecret456'));
    expect(find.byKey(const ValueKey('reset-done')), findsOneWidget);
  });

  testWidgets('reset with the typed code and an expired link (spec 017)', (tester) async {
    api.accountError = const ApiError(status: 400, code: 2012, message: 'invalid');
    await open(tester, '/account/reset-password');
    await tester.enterText(find.byKey(const ValueKey('reset-code')), 'typed-code');
    await tester.enterText(find.byKey(const ValueKey('reset-password')), 'newSecret456');
    await tester.enterText(find.byKey(const ValueKey('reset-repeat')), 'newSecret456');
    await tester.tap(find.byKey(const ValueKey('reset-submit')));
    await settle(tester);

    expect(api.calls, contains('reset:typed-code:newSecret456'));
    expect(find.text('Link inválido, expirado ou já usado. Peça um novo.'), findsOneWidget);
    expect(find.byKey(const ValueKey('reset-done')), findsNothing);
  });

  testWidgets('link of the new e-mail confirms it (spec 017)', (tester) async {
    await open(tester, '/account/confirm-email?token=tok-2');
    await settle(tester);
    expect(api.calls, contains('email-confirm:tok-2'));
    expect(find.text('E-mail alterado! Agora o login é feito com maria.nova@example.com.'), findsOneWidget);
  });

  testWidgets('profile asks for a new e-mail with the password and can cancel it (spec 017)', (tester) async {
    await open(tester, '/profile', loggedIn: true);
    await settle(tester);
    expect(find.text('E-mail atual (login): maria@example.com'), findsOneWidget);
    expect(find.byKey(const ValueKey('email-pending')), findsNothing);

    await tester.enterText(find.byKey(const ValueKey('email-new')), 'maria.nova@example.com');
    await tester.enterText(find.byKey(const ValueKey('email-password')), 'secret123');
    await tester.ensureVisible(find.byKey(const ValueKey('email-submit')));
    await tester.tap(find.byKey(const ValueKey('email-submit')));
    await settle(tester);

    expect(api.calls, contains('email:maria.nova@example.com:secret123'));
    expect(find.byKey(const ValueKey('email-pending')), findsOneWidget);
    expect(find.textContaining('Aguardando a confirmação de maria.nova@example.com'), findsOneWidget);

    await tester.ensureVisible(find.byKey(const ValueKey('email-cancel')));
    await tester.tap(find.byKey(const ValueKey('email-cancel')));
    await settle(tester);
    expect(api.calls, contains('email-cancel'));
    expect(find.byKey(const ValueKey('email-pending')), findsNothing);
  });

  testWidgets('profile changes the password and logs in again with the new one (spec 017)', (tester) async {
    final logins = <String>[];
    tokenAnswer = (r) {
      logins.add(r.body);
      return http.Response('{"access_token":"c-2","refresh_token":"r-2"}', 200);
    };
    await open(tester, '/profile', loggedIn: true);
    await settle(tester);

    await tester.enterText(find.byKey(const ValueKey('password-current')), 'secret123');
    await tester.enterText(find.byKey(const ValueKey('password-new')), 'newSecret456');
    await tester.enterText(find.byKey(const ValueKey('password-repeat')), 'newSecret456');
    await tester.ensureVisible(find.byKey(const ValueKey('password-submit')));
    await tester.tap(find.byKey(const ValueKey('password-submit')));
    await settle(tester);

    expect(api.calls, contains('password:secret123:newSecret456'));
    expect(logins.single, contains('grant_type=password'));
    expect(logins.single, contains('password=newSecret456'));
    expect(session.isLoggedIn, isTrue);
    expect(store.values['access'], 'c-2');
    expect(find.text('Senha alterada. As sessões dos outros aparelhos foram encerradas.'), findsOneWidget);
  });

  testWidgets('wrong current password keeps the session (spec 017)', (tester) async {
    api.accountError = const ApiError(status: 422, code: 2013, message: 'mismatch');
    await open(tester, '/profile', loggedIn: true);
    await settle(tester);

    await tester.enterText(find.byKey(const ValueKey('password-current')), 'wrong123');
    await tester.enterText(find.byKey(const ValueKey('password-new')), 'newSecret456');
    await tester.enterText(find.byKey(const ValueKey('password-repeat')), 'newSecret456');
    await tester.ensureVisible(find.byKey(const ValueKey('password-submit')));
    await tester.tap(find.byKey(const ValueKey('password-submit')));
    await settle(tester);

    expect(find.text('A senha atual não confere.'), findsOneWidget);
    expect(session.isLoggedIn, isTrue);
    expect(store.values['access'], 'c-1');
  });
}
