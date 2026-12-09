import 'dart:convert';

import 'package:cinegate_app/api/api_client.dart';
import 'package:cinegate_app/api/api_error.dart';
import 'package:cinegate_app/api/cinegate_api.dart';
import 'package:cinegate_app/config/app_config.dart';
import 'package:cinegate_app/session/session.dart';
import 'package:cinegate_app/session/token_store.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

const config = AppConfig(apiBaseUrl: 'http://router', accessCode: 'APP-WEB', clientId: 'app', clientSecret: 'secret');
const prefix = 'http://router/huntercodexs/api/v1/cinegate';

http.Response json(Object body, [int status = 200]) =>
    http.Response.bytes(utf8.encode(jsonEncode(body)), status, headers: {'content-type': 'application/json'});

void main() {
  late List<http.Request> requests;
  late MemoryTokenStore store;

  (HttpCineGateApi, Session) build(http.Response Function(http.Request) handler) {
    final client = MockClient((request) async {
      requests.add(request);
      return handler(request);
    });
    final session = Session(config: config, store: store, httpClient: client);
    return (HttpCineGateApi(ApiClient(config: config, session: session)), session);
  }

  setUp(() {
    requests = [];
    store = MemoryTokenStore();
  });

  test('anonymous calls get a client_credentials token and send the Access-Code', () async {
    final (api, _) = build((r) => r.url.path.endsWith('/oauth/token')
        ? json({'access_token': 'anon-1'})
        : json([
            {'id': 'p1', 'code': 'CINE-DEMO', 'name': 'Cine Demo'}
          ]));

    final partners = await api.partners();

    expect(partners.single.name, 'Cine Demo');
    final token = requests[0];
    expect(token.headers['Authorization'], 'Basic ${base64Encode(utf8.encode('app:secret'))}');
    expect(token.bodyFields['grant_type'], 'client_credentials');
    expect(requests[1].url.toString(), '$prefix/partners');
    expect(requests[1].headers['Authorization'], 'Bearer anon-1');
    expect(requests[1].headers['Access-Code'], 'APP-WEB');
  });

  test('login keeps the tokens; a 401 refreshes once and repeats the call', () async {
    var meCalls = 0;
    final (api, session) = build((r) {
      if (r.url.path.endsWith('/oauth/token')) {
        return r.bodyFields['grant_type'] == 'password'
            ? json({'access_token': 'c-1', 'refresh_token': 'r-1'})
            : json({'access_token': 'c-2', 'refresh_token': 'r-2'});
      }
      meCalls++;
      return r.headers['Authorization'] == 'Bearer c-1'
          ? json({'code': 50001, 'message': 'expired'}, 401)
          : json({'userId': 'u1', 'name': 'Maria', 'email': 'm@x.com', 'status': 'ACTIVE'});
    });

    await session.login(' m@x.com ', 'secret123');
    final me = await api.me();

    expect(me.name, 'Maria');
    expect(meCalls, 2);
    expect(requests.where((r) => r.url.path.endsWith('/oauth/token')).last.bodyFields,
        {'grant_type': 'refresh_token', 'refresh_token': 'r-1'});
    expect(store.values['access'], 'c-2');
    expect(store.values['email'], 'm@x.com');
  });

  test('a failed refresh ends the session', () async {
    store.values.addAll({'access': 'old', 'refresh': 'bad'});
    final (api, session) = build((r) => r.url.path.endsWith('/oauth/token')
        ? json({'error': 'invalid_grant', 'error_description': 'Invalid refresh token'}, 400)
        : json({'code': 50001}, 401));
    await session.restore();
    expect(session.isLoggedIn, isTrue);

    await expectLater(api.ordersPage(1), throwsA(isA<ApiError>().having((e) => e.needsLogin, 'needsLogin', isTrue)));

    expect(session.isLoggedIn, isFalse);
    expect(store.values, isEmpty);
  });

  test('errors of the services, the ROUTER and the token endpoint', () async {
    final (api, session) = build((r) {
      if (r.url.path.endsWith('/oauth/token') && r.bodyFields['grant_type'] == 'password') {
        return json({'error': 'invalid_grant', 'error_description': 'account not verified'}, 400);
      }
      if (r.url.path.endsWith('/oauth/token')) return json({'access_token': 'anon'});
      return r.url.path.endsWith('/orders')
          ? json({'errorCode': 5025, 'message': 'Sales are closed for this showtime'}, 409)
          : json({'code': 50009, 'message': 'route not allowed'}, 403);
    });

    await expectLater(
        api.reserve(partnerId: 'p', showtimeId: '1', seats: ['A1'], lateEntryAccepted: false, idempotencyKey: 'k'),
        throwsA(isA<ApiError>().having((e) => e.code, 'code', 5025).having((e) => e.status, 'status', 409)));
    await expectLater(api.partners(), throwsA(isA<ApiError>().having((e) => e.code, 'code', 50009)));
    await expectLater(
        session.login('m@x.com', 'x'),
        throwsA(isA<ApiError>()
            .having((e) => e.oauthError, 'oauthError', 'invalid_grant')
            .having((e) => e.message, 'message', 'account not verified')));
  });

  test('reservation sends the Idempotency-Key and the late entry acceptance', () async {
    final (api, _) = build((r) => r.url.path.endsWith('/oauth/token')
        ? json({'access_token': 'anon'})
        : json({
            'id': 'o1',
            'movieTitle': 'Filme',
            'startsAt': '2026-12-08T19:00:00',
            'seats': ['A1'],
            'status': 'RESERVED'
          }, 201));

    final order = await api.reserve(
        partnerId: 'p1', showtimeId: '1', seats: ['A1'], lateEntryAccepted: true, idempotencyKey: 'key-1');

    expect(order.id, 'o1');
    final request = requests.last;
    expect(request.headers['Idempotency-Key'], 'key-1');
    expect(jsonDecode(request.body), {
      'partnerId': 'p1',
      'showtimeId': '1',
      'seats': ['A1'],
      'lateEntryAccepted': true
    });
  });

  test('cancel without a body before paying and with the reason after it', () async {
    final (api, _) = build((r) => r.url.path.endsWith('/oauth/token')
        ? json({'access_token': 'anon'})
        : json({'id': 'o1', 'movieTitle': 'F', 'startsAt': '2026-12-08T19:00:00', 'status': 'CANCELED'}));

    await api.cancel('o1');
    expect(requests.last.body, isEmpty);
    await api.cancel('o1', reason: 'OTHER', comment: 'Cannot go');
    expect(jsonDecode(requests.last.body), {'reason': 'OTHER', 'comment': 'Cannot go'});
  });

  test('postal code lookup sends the rules code of the app (D3)', () async {
    final (api, _) = build((r) => r.url.path.endsWith('/oauth/token')
        ? json({'access_token': 'anon'})
        : json(
            {'cep': '01001-000', 'logradouro': 'Praça da Sé', 'bairro': 'Sé', 'localidade': 'São Paulo', 'uf': 'SP'}));

    final address = await api.address('01001000');

    expect(address.toString(), 'Praça da Sé · Sé · São Paulo/SP');
    expect(requests.last.url.toString(), '$prefix/address');
    expect(jsonDecode(requests.last.body), {'rulesCode': 'XYZ12345', 'postalCode': '01001000'});
  });

  test('orders page by page: page from 0 and the total in X-Total-Count (spec 036)', () async {
    final (api, _) = build((request) => request.url.path.endsWith('/oauth/token')
        ? json({'access_token': 'a-1'})
        : http.Response('[]', 200, headers: {'x-total-count': '41', 'x-page': '2'}));
    final page = await api.ordersPage(3);
    final orders = requests.lastWhere((r) => r.url.path.endsWith('/orders'));
    expect(orders.url.queryParameters, {'page': '2', 'size': '20'});
    expect(page.total, 41);
    expect(page.pages, 3);
    expect(page.page, 3);
  });

  test('account self-service routes (spec 017)', () async {
    final (api, _) = build((r) {
      if (r.url.path.endsWith('/oauth/token')) return json({'access_token': 'a'});
      if (r.url.path.endsWith('/email/confirmation')) return json({'email': 'maria.nova@example.com'});
      if (r.url.path.endsWith('/me/email')) {
        return json({
          'userId': 'u1',
          'name': 'Maria',
          'email': 'maria@example.com',
          'status': 'ACTIVE',
          'pendingEmail': r.method == 'POST' ? 'maria.nova@example.com' : null
        });
      }
      return http.Response('', r.url.path.endsWith('/forgot') ? 202 : 204);
    });

    await api.forgotPassword('maria@example.com');
    await api.resetPassword(token: 't1', newPassword: 'newSecret456');
    await api.changePassword(currentPassword: 'secret123', newPassword: 'newSecret456');
    expect(
        (await api.requestEmailChange(newEmail: 'maria.nova@example.com', currentPassword: 'secret123')).pendingEmail,
        'maria.nova@example.com');
    expect((await api.cancelEmailChange()).pendingEmail, isNull);
    expect(await api.confirmEmailChange('t2'), 'maria.nova@example.com');

    final calls = requests.where((r) => !r.url.path.endsWith('/oauth/token')).toList();
    expect(calls.map((r) => '${r.method} ${r.url.path.replaceFirst('/huntercodexs/api/v1/cinegate', '')}'), [
      'POST /accounts/password/forgot',
      'POST /accounts/password/reset',
      'PUT /accounts/me/password',
      'POST /accounts/me/email',
      'DELETE /accounts/me/email',
      'POST /accounts/email/confirmation',
    ]);
    expect(jsonDecode(calls[1].body), {'token': 't1', 'newPassword': 'newSecret456'});
    expect(jsonDecode(calls[2].body), {'currentPassword': 'secret123', 'newPassword': 'newSecret456'});
    expect(jsonDecode(calls[3].body), {'newEmail': 'maria.nova@example.com', 'currentPassword': 'secret123'});
  });

  test('no answer is a network error', () async {
    final client = MockClient((request) async => throw http.ClientException('refused'));
    final session = Session(config: config, store: store, httpClient: client);
    await expectLater(session.accessToken(), throwsA(isA<ApiError>().having((e) => e.isNetwork, 'isNetwork', isTrue)));
  });
}
