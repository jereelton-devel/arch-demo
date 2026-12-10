import 'package:cinegate_app/api/api_error.dart';
import 'package:cinegate_app/api/cinegate_api.dart';
import 'package:cinegate_app/domain/storefront.dart';
import 'package:cinegate_app/models/account.dart';
import 'package:cinegate_app/models/catalog.dart';
import 'package:cinegate_app/models/order.dart';

import 'fixtures.dart' as fx;

/// Backend of the screen tests: answers from fields and records the calls.
class FakeApi implements CineGateApi {
  List<Partner> partnerList = const [fx.cineDemo];
  List<Showtime> showtimeList = [fx.showtime()];

  /// Showtimes of other cinemas (spec 036); a cinema not here answers [showtimeList].
  Map<String, List<Showtime>> showtimesByPartner = {};

  /// Total of orders told by the platform (X-Total-Count).
  int orderTotal = 1;
  final List<int> orderPages = [];
  Order current = fx.orderOf();
  Object? reserveError;
  List<Object> payErrors = [];
  Object? signUpError;
  Object? verifyError;
  final List<String> calls = [];
  Map<String, dynamic> lastReserve = {};
  Map<String, dynamic> lastPay = {};
  Map<String, String?> lastCancel = {};
  SignUpData? lastSignUp;

  @override
  Future<List<Partner>> partners() async => partnerList;

  @override
  Future<List<Showtime>> showtimes(String partnerId) async => showtimesByPartner[partnerId] ?? showtimeList;

  @override
  Future<Showtime> showtime(String partnerId, String showtimeId) async =>
      (showtimesByPartner[partnerId] ?? showtimeList).firstWhere((s) => s.id == showtimeId);

  @override
  Future<Terms> terms() async => const Terms(version: '1.3', content: '# Termos de uso\n\nTexto.');

  @override
  Future<void> signUp(SignUpData data) async {
    lastSignUp = data;
    if (signUpError != null) throw signUpError!;
  }

  @override
  Future<PostalAddress> address(String postalCode) async {
    calls.add('address:$postalCode');
    return const PostalAddress(street: 'Praça da Sé', district: 'Sé', city: 'São Paulo', state: 'SP');
  }

  @override
  Future<void> verifyEmail(String token) async {
    calls.add('verify:$token');
    if (verifyError != null) throw verifyError!;
  }

  @override
  Future<void> resendVerification(String email) async => calls.add('resend:$email');

  @override
  Future<Account> me() async => Account(
      userId: 'u1',
      name: 'Maria',
      email: 'maria@example.com',
      status: 'ACTIVE',
      document: '***.982.247-**',
      pendingEmail: pendingEmail);

  @override
  Future<Account> updateMe({required String name, String? phone, DateTime? birthDate}) async => me();

  @override
  Future<Account> acceptTerms(String version) async => me();

  /* ---------- spec 017 ---------- */
  String? pendingEmail;
  Object? accountError;

  Future<void> _account(String call) async {
    calls.add(call);
    if (accountError != null) throw accountError!;
  }

  @override
  Future<void> forgotPassword(String email) => _account('forgot:$email');

  @override
  Future<void> resetPassword({required String token, required String newPassword}) =>
      _account('reset:$token:$newPassword');

  @override
  Future<void> changePassword({required String currentPassword, required String newPassword}) =>
      _account('password:$currentPassword:$newPassword');

  @override
  Future<Account> requestEmailChange({required String newEmail, required String currentPassword}) async {
    await _account('email:$newEmail:$currentPassword');
    pendingEmail = newEmail;
    return me();
  }

  @override
  Future<Account> cancelEmailChange() async {
    await _account('email-cancel');
    pendingEmail = null;
    return me();
  }

  @override
  Future<String> confirmEmailChange(String token) async {
    await _account('email-confirm:$token');
    return 'maria.nova@example.com';
  }

  @override
  Future<PageOf<Order>> ordersPage(int page) async {
    orderPages.add(page);
    return PageOf.server([current], page, orderTotal);
  }

  @override
  Future<Order> order(String id) async => current;

  @override
  Future<Order> reserve({
    required String partnerId,
    required String showtimeId,
    required List<String> seats,
    required bool lateEntryAccepted,
    required String idempotencyKey,
  }) async {
    lastReserve = {'seats': seats, 'lateEntryAccepted': lateEntryAccepted, 'key': idempotencyKey};
    if (reserveError != null) throw reserveError!;
    return current;
  }

  @override
  Future<Order> chooseTickets(String orderId, Map<String, String> ticketTypeBySeat) async {
    calls.add('tickets:$ticketTypeBySeat');
    return current;
  }

  @override
  Future<Order> confirm(String orderId) async {
    calls.add('confirm');
    return current = fx.orderOf(status: 'CONFIRMED');
  }

  @override
  Future<Order> pay(String orderId, {required String method, bool lateEntryAccepted = false}) async {
    lastPay = {'method': method, 'lateEntryAccepted': lateEntryAccepted};
    calls.add('pay:$method:$lateEntryAccepted');
    if (payErrors.isNotEmpty) throw payErrors.removeAt(0);
    return current = fx.orderOf(status: 'PAYMENT_PENDING', extra: {
      'charge': method == 'PIX'
          ? {'method': method, 'pixQrCode': 'PIX-PARTNER-SIM|c-1|45.00', 'expiresAt': '2026-12-08T18:10:00'}
          : {'method': method, 'checkoutUrl': 'http://localhost:4300/checkout/c-1', 'expiresAt': '2026-12-08T18:10:00'},
    });
  }

  @override
  Future<Order> cancel(String orderId, {String? reason, String? comment}) async {
    lastCancel = {'reason': reason, 'comment': comment};
    return current = fx.orderOf(status: reason == null ? 'CANCELED' : 'REFUNDED', extra: {
      'cancelReason': 'CUSTOMER',
      'customerCancelReason': reason,
      'refundRequestedAt': '2026-12-08T18:05:00'
    });
  }
}

const lateEntryRequired = ApiError(status: 409, code: 5026, message: 'accept the late entry');
