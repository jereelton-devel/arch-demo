import 'package:cinegate_app/domain/cancel_window.dart';
import 'package:cinegate_app/domain/cpf.dart';
import 'package:cinegate_app/domain/formats.dart';
import 'package:cinegate_app/domain/ids.dart';
import 'package:cinegate_app/domain/sales_window.dart';
import 'package:cinegate_app/domain/seat_map.dart';
import 'package:cinegate_app/models/catalog.dart';
import 'package:cinegate_app/models/order.dart';
import 'package:flutter_test/flutter_test.dart';

import 'fixtures.dart';

void main() {
  group('seat grid', () {
    test('rows by letter and columns by number, gaps kept', () {
      final grid = SeatGrid.of([seat('B2'), seat('A1'), seat('A3'), seat('B1', status: SeatStatus.sold)]);
      expect(grid.rows, ['A', 'B']);
      expect(grid.columns, 3);
      expect(grid.at('A', 2), isNull);
      expect(grid.at('B', 1)!.status, SeatStatus.sold);
    });

    test('seat codes in room order', () {
      final codes = ['B1', 'A10', 'A2', 'AA1', 'C3']..sort(compareSeatCodes);
      expect(codes, ['A2', 'A10', 'B1', 'C3', 'AA1']);
    });
  });

  group('sales window (spec 033)', () {
    test('open before the start, late sale after it, closed 40 min before the end', () {
      final s = showtime(startsAt: now.add(const Duration(minutes: 10)), endsAt: now.add(const Duration(minutes: 130)));
      expect(saleStateOf(s, now), SaleState.open);
      expect(saleStateOf(s, now.add(const Duration(minutes: 30))), SaleState.lateSale);
      expect(minutesSinceStart(s, now.add(const Duration(minutes: 30))), 20);
      expect(saleStateOf(s, now.add(const Duration(minutes: 90))), SaleState.closed);
    });

    test('without the end, only until the start', () {
      final s = showtime(startsAt: now, endsAt: null);
      expect(saleStateOf(s, now.subtract(const Duration(seconds: 1))), SaleState.open);
      expect(saleStateOf(s, now), SaleState.closed);
    });

    test('free share of the room', () {
      expect(freeRatio([seat('A1'), seat('A2', status: SeatStatus.sold)]), 0.5);
      expect(freeRatio([]), 0);
    });
  });

  group('cancel window (spec 033)', () {
    test('15 minutes after the paid confirmation', () {
      final order = orderOf(status: 'PAID', extra: {'paidConfirmedAt': '2026-12-08T18:00:00'});
      expect(cancelTimeLeft(order, now.add(const Duration(minutes: 5))), const Duration(minutes: 10));
      expect(cancelTimeLeft(order, now.add(const Duration(minutes: 15))), isNull);
      expect(cancelTimeLeft(orderOf(status: 'CONFIRMED'), now), isNull);
    });
  });

  test('CPF check digits and mask', () {
    expect(isValidCpf('529.982.247-25'), isTrue);
    expect(isValidCpf('529.982.247-26'), isFalse);
    expect(isValidCpf('111.111.111-11'), isFalse);
    expect(formatCpf('52998224725'), '529.982.247-25');
  });

  test('dates and countdown', () {
    expect(parseBrDate('31/12/1990'), DateTime(1990, 12, 31));
    expect(parseBrDate('31/02/1990'), isNull);
    expect(formatCountdown(const Duration(minutes: 9, seconds: 5)), '09:05');
    expect(formatCountdown(const Duration(seconds: -3)), '00:00');
  });

  test('uuid v4 for the idempotency key', () {
    final id = uuidV4();
    expect(RegExp(r'^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$').hasMatch(id), isTrue);
    expect(uuidV4(), isNot(id));
  });

  test('order JSON: UTC dates, charge and status', () {
    final order = orderOf(status: 'PAYMENT_PENDING', extra: {
      'charge': {'method': 'PIX', 'pixQrCode': 'PIX-PARTNER-SIM|c-1|30.00', 'expiresAt': '2026-12-08T18:08:00'},
    });
    expect(order.status, OrderStatus.paymentPending);
    expect(order.startsAt, DateTime.utc(2026, 12, 8, 19));
    expect(order.deadline, DateTime.utc(2026, 12, 8, 18, 8));
    expect(order.charge!.isPix, isTrue);
  });
}
