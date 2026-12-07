import 'catalog.dart';
import 'json.dart';

enum OrderStatus { reserved, confirmed, paymentPending, paid, canceled, refunded, unknown }

OrderStatus orderStatusOf(String? value) => switch (value) {
      'RESERVED' => OrderStatus.reserved,
      'CONFIRMED' => OrderStatus.confirmed,
      'PAYMENT_PENDING' => OrderStatus.paymentPending,
      'PAID' => OrderStatus.paid,
      'CANCELED' => OrderStatus.canceled,
      'REFUNDED' => OrderStatus.refunded,
      _ => OrderStatus.unknown,
    };

class OrderItem {
  const OrderItem({required this.seat, required this.ticketType, required this.price});

  final String seat;
  final String ticketType;
  final double price;

  factory OrderItem.fromJson(Map<String, dynamic> json) => OrderItem(
      seat: json['seat'] as String, ticketType: json['ticketType'] as String, price: money(json['price']));
}

class Charge {
  const Charge({required this.method, this.checkoutUrl, this.pixQrCode, this.expiresAt});

  final String method;
  final String? checkoutUrl;
  final String? pixQrCode;
  final DateTime? expiresAt;

  bool get isPix => method == 'PIX';

  factory Charge.fromJson(Map<String, dynamic> json) => Charge(
        method: json['method'] as String,
        checkoutUrl: json['checkoutUrl'] as String?,
        pixQrCode: json['pixQrCode'] as String?,
        expiresAt: utc(json['expiresAt']),
      );
}

class Payment {
  const Payment({required this.method, this.transactionId, this.paidAt, required this.amount});

  final String method;
  final String? transactionId;
  final DateTime? paidAt;
  final double amount;

  factory Payment.fromJson(Map<String, dynamic> json) => Payment(
        method: json['method'] as String? ?? '',
        transactionId: json['transactionId'] as String?,
        paidAt: utc(json['paidAt']),
        amount: money(json['amount']),
      );
}

class Ticket {
  const Ticket({required this.seat, required this.code});

  final String seat;
  final String code;

  factory Ticket.fromJson(Map<String, dynamic> json) =>
      Ticket(seat: json['seat'] as String, code: json['code'] as String);
}

class Order {
  const Order({
    required this.id,
    required this.partnerId,
    required this.showtimeId,
    required this.movieTitle,
    required this.startsAt,
    required this.endsAt,
    required this.seats,
    required this.ticketTypes,
    required this.items,
    required this.total,
    required this.expiresAt,
    required this.status,
    required this.statusName,
    this.cancelReason,
    this.charge,
    this.payment,
    this.lateChargeAt,
    this.refundRequestedAt,
    this.refundedAt,
    this.invoiceNumber,
    this.invoiceOverdue = false,
    this.invoiceCanceledAt,
    this.lateEntryAcceptedAt,
    this.paidConfirmedAt,
    this.customerCancelReason,
    this.customerCancelComment,
    this.tickets = const [],
    this.ticketsSent = false,
    this.createdAt,
  });

  final String id;
  final String partnerId;
  final String showtimeId;
  final String movieTitle;
  final DateTime startsAt;
  final DateTime? endsAt;
  final List<String> seats;
  final List<TicketType> ticketTypes;
  final List<OrderItem> items;
  final double? total;
  final DateTime? expiresAt;
  final OrderStatus status;
  final String statusName;
  final String? cancelReason;
  final Charge? charge;
  final Payment? payment;
  final DateTime? lateChargeAt;
  final DateTime? refundRequestedAt;
  final DateTime? refundedAt;
  final String? invoiceNumber;
  final bool invoiceOverdue;
  final DateTime? invoiceCanceledAt;
  final DateTime? lateEntryAcceptedAt;
  final DateTime? paidConfirmedAt;
  final String? customerCancelReason;
  final String? customerCancelComment;
  final List<Ticket> tickets;
  final bool ticketsSent;
  final DateTime? createdAt;

  /// Seats still held in the partner waiting for the customer.
  bool get isOpen =>
      status == OrderStatus.reserved || status == OrderStatus.confirmed || status == OrderStatus.paymentPending;

  /// Deadline shown in the reservation bar: the charge deadline while paying, else the reservation end.
  DateTime? get deadline => status == OrderStatus.paymentPending ? (charge?.expiresAt ?? expiresAt) : expiresAt;

  factory Order.fromJson(Map<String, dynamic> json) {
    final status = json['status'] as String?;
    return Order(
      id: json['id'] as String,
      partnerId: json['partnerId'] as String? ?? '',
      showtimeId: json['showtimeId']?.toString() ?? '',
      movieTitle: json['movieTitle'] as String? ?? '',
      startsAt: utc(json['startsAt'])!,
      endsAt: utc(json['endsAt']),
      seats: (json['seats'] as List? ?? const []).cast<String>(),
      ticketTypes: listOf(json['ticketTypes'], TicketType.fromJson),
      items: listOf(json['items'], OrderItem.fromJson),
      total: json['total'] == null ? null : money(json['total']),
      expiresAt: utc(json['expiresAt']),
      status: orderStatusOf(status),
      statusName: status ?? '',
      cancelReason: json['cancelReason'] as String?,
      charge: json['charge'] == null ? null : Charge.fromJson(json['charge'] as Map<String, dynamic>),
      payment: json['payment'] == null ? null : Payment.fromJson(json['payment'] as Map<String, dynamic>),
      lateChargeAt: utc(json['lateChargeAt']),
      refundRequestedAt: utc(json['refundRequestedAt']),
      refundedAt: utc(json['refundedAt']),
      invoiceNumber: json['invoiceNumber'] as String?,
      invoiceOverdue: json['invoiceOverdue'] as bool? ?? false,
      invoiceCanceledAt: utc(json['invoiceCanceledAt']),
      lateEntryAcceptedAt: utc(json['lateEntryAcceptedAt']),
      paidConfirmedAt: utc(json['paidConfirmedAt']),
      customerCancelReason: json['customerCancelReason'] as String?,
      customerCancelComment: json['customerCancelComment'] as String?,
      tickets: listOf(json['tickets'], Ticket.fromJson),
      ticketsSent: json['ticketsSent'] as bool? ?? false,
      createdAt: utc(json['createdAt']),
    );
  }
}
