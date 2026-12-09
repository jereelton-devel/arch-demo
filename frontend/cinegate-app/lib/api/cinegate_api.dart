import '../domain/storefront.dart';
import '../models/account.dart';
import '../models/catalog.dart';
import '../models/order.dart';
import 'api_client.dart';

/// Calls of the customer app to the platform (only the routes of the APP-WEB access code). An interface, so the
/// screens are tested with a fake backend.
abstract class CineGateApi {
  Future<List<Partner>> partners();

  Future<List<Showtime>> showtimes(String partnerId);

  Future<Showtime> showtime(String partnerId, String showtimeId);

  Future<Terms> terms();

  Future<void> signUp(SignUpData data);

  /// Address of a postal code (8 digits), to show it in the sign-up form.
  Future<PostalAddress> address(String postalCode);

  Future<void> verifyEmail(String token);

  Future<void> resendVerification(String email);

  Future<Account> me();

  Future<Account> updateMe({required String name, String? phone, DateTime? birthDate});

  Future<Account> acceptTerms(String version);

  /// Spec 017: always accepted (does not tell whether the e-mail has an account).
  Future<void> forgotPassword(String email);

  /// Spec 017: new password with the token (link or code) of the e-mail.
  Future<void> resetPassword({required String token, required String newPassword});

  /// Spec 017: every session ends, so the caller logs in again with the new password.
  Future<void> changePassword({required String currentPassword, required String newPassword});

  /// Spec 017: the link goes to the new e-mail; the account keeps the current one until the confirmation.
  Future<Account> requestEmailChange({required String newEmail, required String currentPassword});

  Future<Account> cancelEmailChange();

  /// Spec 017: returns the e-mail of the account after the change.
  Future<String> confirmEmailChange(String token);

  /// One page of the orders, newest first ([page] from 1; spec 036, the platform counts from 0).
  Future<PageOf<Order>> ordersPage(int page);

  Future<Order> order(String id);

  /// [idempotencyKey]: the same key for the retries of one reservation (no second order in the partner).
  Future<Order> reserve({
    required String partnerId,
    required String showtimeId,
    required List<String> seats,
    required bool lateEntryAccepted,
    required String idempotencyKey,
  });

  Future<Order> chooseTickets(String orderId, Map<String, String> ticketTypeBySeat);

  Future<Order> confirm(String orderId);

  Future<Order> pay(String orderId, {required String method, bool lateEntryAccepted = false});

  /// Before paying: no reason. A PAID order (spec 033): reason (and comment) required.
  Future<Order> cancel(String orderId, {String? reason, String? comment});
}

class HttpCineGateApi implements CineGateApi {
  HttpCineGateApi(this.client);

  final ApiClient client;

  @override
  Future<List<Partner>> partners() async =>
      (await client.get('/partners') as List).map((e) => Partner.fromJson(e as Map<String, dynamic>)).toList();

  @override
  Future<List<Showtime>> showtimes(String partnerId) async =>
      (await client.get('/partners/$partnerId/showtimes') as List)
          .map((e) => Showtime.fromJson(e as Map<String, dynamic>, partnerId))
          .toList();

  @override
  Future<Showtime> showtime(String partnerId, String showtimeId) async => Showtime.fromJson(
      await client.get('/partners/$partnerId/showtimes/$showtimeId') as Map<String, dynamic>, partnerId);

  @override
  Future<Terms> terms() async => Terms.fromJson(await client.get('/accounts/terms') as Map<String, dynamic>);

  @override
  Future<void> signUp(SignUpData data) => client.post('/accounts/sign-up', body: data.toJson());

  @override
  Future<PostalAddress> address(String postalCode) async => PostalAddress.fromJson(
      await client.post('/address', body: {'rulesCode': client.config.rulesCode, 'postalCode': postalCode})
          as Map<String, dynamic>);

  @override
  Future<void> verifyEmail(String token) => client.post('/accounts/verification', body: {'token': token});

  @override
  Future<void> resendVerification(String email) => client.post('/accounts/verification/resend', body: {'email': email});

  @override
  Future<Account> me() async => Account.fromJson(await client.get('/accounts/me') as Map<String, dynamic>);

  @override
  Future<Account> updateMe({required String name, String? phone, DateTime? birthDate}) async =>
      Account.fromJson(await client.put('/accounts/me', body: {
        'name': name,
        if (phone != null && phone.isNotEmpty) 'phone': phone,
        if (birthDate != null) 'birthDate': birthDate.toIso8601String().substring(0, 10),
      }) as Map<String, dynamic>);

  @override
  Future<Account> acceptTerms(String version) async => Account.fromJson(
      await client.post('/accounts/me/terms', body: {'acceptedTermsVersion': version}) as Map<String, dynamic>);

  @override
  Future<void> forgotPassword(String email) => client.post('/accounts/password/forgot', body: {'email': email});

  @override
  Future<void> resetPassword({required String token, required String newPassword}) =>
      client.post('/accounts/password/reset', body: {'token': token, 'newPassword': newPassword});

  @override
  Future<void> changePassword({required String currentPassword, required String newPassword}) =>
      client.put('/accounts/me/password', body: {'currentPassword': currentPassword, 'newPassword': newPassword});

  @override
  Future<Account> requestEmailChange({required String newEmail, required String currentPassword}) async =>
      Account.fromJson(await client.post('/accounts/me/email',
          body: {'newEmail': newEmail, 'currentPassword': currentPassword}) as Map<String, dynamic>);

  @override
  Future<Account> cancelEmailChange() async =>
      Account.fromJson(await client.send('DELETE', '/accounts/me/email') as Map<String, dynamic>);

  @override
  Future<String> confirmEmailChange(String token) async =>
      ((await client.post('/accounts/email/confirmation', body: {'token': token}) as Map<String, dynamic>)['email']
          as String?) ??
      '';

  @override
  Future<PageOf<Order>> ordersPage(int page) async {
    final (body, headers) =
        await client.getWithHeaders('/orders', query: {'page': '${page - 1}', 'size': '${PageOf.size}'});
    final items = (body as List).map((e) => Order.fromJson(e as Map<String, dynamic>)).toList();
    return PageOf.server(items, page, int.tryParse(headers['x-total-count'] ?? '') ?? items.length);
  }

  @override
  Future<Order> order(String id) async => Order.fromJson(await client.get('/orders/$id') as Map<String, dynamic>);

  @override
  Future<Order> reserve({
    required String partnerId,
    required String showtimeId,
    required List<String> seats,
    required bool lateEntryAccepted,
    required String idempotencyKey,
  }) async =>
      Order.fromJson(await client.post('/orders', headers: {
        'Idempotency-Key': idempotencyKey
      }, body: {
        'partnerId': partnerId,
        'showtimeId': showtimeId,
        'seats': seats,
        if (lateEntryAccepted) 'lateEntryAccepted': true,
      }) as Map<String, dynamic>);

  @override
  Future<Order> chooseTickets(String orderId, Map<String, String> ticketTypeBySeat) async =>
      Order.fromJson(await client.put('/orders/$orderId/tickets', body: {
        'quantity': ticketTypeBySeat.length,
        'items': [
          for (final entry in ticketTypeBySeat.entries) {'seat': entry.key, 'ticketType': entry.value}
        ],
      }) as Map<String, dynamic>);

  @override
  Future<Order> confirm(String orderId) async =>
      Order.fromJson(await client.post('/orders/$orderId/confirm') as Map<String, dynamic>);

  @override
  Future<Order> pay(String orderId, {required String method, bool lateEntryAccepted = false}) async =>
      Order.fromJson(await client.post('/orders/$orderId/pay', body: {
        'method': method,
        if (lateEntryAccepted) 'lateEntryAccepted': true,
      }) as Map<String, dynamic>);

  @override
  Future<Order> cancel(String orderId, {String? reason, String? comment}) async => Order.fromJson(await client.post(
        '/orders/$orderId/cancel',
        body: reason == null ? null : {'reason': reason, if (comment != null && comment.isNotEmpty) 'comment': comment},
      ) as Map<String, dynamic>);
}

/// Cinemas and showtimes of the showcase (spec 036). A cinema that does not answer shows without showtimes, so one
/// partner out of the air does not empty the page.
Future<Catalog> loadCatalog(CineGateApi api) async {
  final partners = await api.partners();
  final showtimes = await Future.wait(partners.map((p) async {
    try {
      return await api.showtimes(p.id);
    } on Exception {
      return <Showtime>[];
    }
  }));
  return Catalog(partners, {for (var i = 0; i < partners.length; i++) partners[i].id: showtimes[i]});
}
