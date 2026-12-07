import '../models/order.dart';

/// A PAID order may be canceled by the customer up to 15 minutes after the PAID confirmation (spec 033).
const customerCancelWindow = Duration(minutes: 15);

/// Time left to cancel the paid order; null when it cannot be canceled by the customer any more.
Duration? cancelTimeLeft(Order order, DateTime now) {
  if (order.status != OrderStatus.paid) return null;
  final start = order.paidConfirmedAt ?? order.payment?.paidAt;
  if (start == null) return null;
  final left = start.add(customerCancelWindow).difference(now);
  return left > Duration.zero ? left : null;
}

/// Reasons accepted by CINEGATE-ORDER; OTHER needs a comment.
const cancelReasons = ['CHANGE_OF_PLANS', 'WRONG_SHOWTIME', 'WRONG_SEATS', 'LATE_FOR_THE_SHOWTIME', 'OTHER'];
