import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import 'package:qr_flutter/qr_flutter.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../api/api_error.dart';
import '../../api/cinegate_api.dart';
import '../../app_services.dart';
import '../../domain/cancel_window.dart';
import '../../domain/formats.dart';
import '../../l10n_gen.dart';
import '../../models/order.dart';
import '../../theme/tokens.dart';
import '../messages.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/countdown_bar.dart';
import '../widgets/now_builder.dart';
import '../widgets/status_chip.dart';
import 'late_entry_dialog.dart';

/// One order from the reservation to the tickets: ticket types, confirmation, payment in the partner environment
/// (followed until the partner decides), tickets and cancellations. The screen follows the status of the order.
class OrderScreen extends StatefulWidget {
  const OrderScreen({super.key, required this.orderId, this.pollEvery = const Duration(seconds: 3)});

  final String orderId;
  final Duration pollEvery;

  @override
  State<OrderScreen> createState() => _OrderScreenState();
}

class _OrderScreenState extends State<OrderScreen> {
  Order? _order;
  Object? _error;
  bool _busy = false;
  Timer? _poll;

  CineGateApi get _api => context.read<AppServices>().api;

  @override
  void initState() {
    super.initState();
    _reload();
  }

  @override
  void dispose() {
    _poll?.cancel();
    super.dispose();
  }

  Future<void> _reload() async {
    try {
      final order = await _api.order(widget.orderId);
      _show(order);
    } catch (e) {
      if (mounted) setState(() => _error = e);
    }
  }

  void _show(Order order) {
    if (!mounted) return;
    setState(() {
      _order = order;
      _error = null;
    });
    _poll?.cancel();
    if (order.status == OrderStatus.paymentPending) {
      _poll = Timer.periodic(widget.pollEvery, (_) => _reload());
    }
  }

  Future<void> _run(Future<Order> Function() action) async {
    setState(() => _busy = true);
    try {
      _show(await action());
    } catch (e) {
      if (!mounted) return;
      showError(context, e);
      await _reload();
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _confirm(Map<String, String> types) => _run(() async {
        await _api.chooseTickets(widget.orderId, types);
        return _api.confirm(widget.orderId);
      });

  Future<void> _pay(String method) async {
    setState(() => _busy = true);
    try {
      try {
        _show(await _api.pay(widget.orderId, method: method));
      } on ApiError catch (e) {
        if (e.code != 5026 || !mounted) rethrow;
        /*reserved before the start and paying after it: the late entry is accepted now (spec 033, D5)*/
        final order = _order!;
        final minutes = context.read<AppServices>().now().difference(order.startsAt).inMinutes;
        if (!await showLateEntryDialog(context, minutes < 0 ? 0 : minutes)) return;
        _show(await _api.pay(widget.orderId, method: method, lateEntryAccepted: true));
      }
    } catch (e) {
      if (mounted) showError(context, e);
      await _reload();
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _cancelOpen() async {
    final l = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(l.cancelOrder),
        content: Text(l.cancelOrderBody),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: Text(l.back)),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: Text(l.cancelOrder)),
        ],
      ),
    );
    if (ok == true) await _run(() => _api.cancel(widget.orderId));
  }

  Future<void> _cancelPaid() async {
    final result = await showDialog<(String, String)>(context: context, builder: (_) => const CancelPaidDialog());
    if (result != null) await _run(() => _api.cancel(widget.orderId, reason: result.$1, comment: result.$2));
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final order = _order;
    return AppShell(
      child: order == null
          ? (_error != null
              ? ErrorPanel(error: _error!, onRetry: _reload)
              : const Padding(
                  padding: EdgeInsets.all(48), child: Center(child: CircularProgressIndicator(color: Tokens.accent))))
          : Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              TextButton.icon(
                onPressed: () => context.go('/orders'),
                icon: const Icon(Icons.arrow_back_rounded),
                label: Text(l.navOrders),
              ),
              const SizedBox(height: 8),
              _Header(order: order, onExpired: _reload),
              const SizedBox(height: 24),
              AbsorbPointer(absorbing: _busy, child: _body(order)),
              if (_busy) const LinearProgressIndicator(color: Tokens.accent),
            ]),
    );
  }

  Widget _body(Order order) => switch (order.status) {
        OrderStatus.reserved => TicketsStep(order: order, onConfirm: _confirm, onCancel: _cancelOpen),
        OrderStatus.confirmed => PaymentStep(order: order, onPay: _pay, onCancel: _cancelOpen),
        OrderStatus.paymentPending => ChargeStep(order: order),
        OrderStatus.paid => PaidStep(order: order, onCancel: _cancelPaid),
        _ => ClosedStep(order: order),
      };
}

class _Header extends StatelessWidget {
  const _Header({required this.order, required this.onExpired});

  final Order order;
  final VoidCallback onExpired;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final deadline = order.deadline;
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Wrap(spacing: 12, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        Text(order.movieTitle, style: Theme.of(context).textTheme.headlineMedium),
        StatusChip(order: order),
      ]),
      const SizedBox(height: 6),
      Text('${formatDateTime(order.startsAt)} · ${l.orderSeats(order.seats.join(', '))}',
          style: const TextStyle(color: Tokens.textSecondary)),
      if (order.isOpen && deadline != null) ...[
        const SizedBox(height: 14),
        CountdownBar(
          key: ValueKey('${order.statusName}-$deadline'),
          deadline: deadline,
          label: order.status == OrderStatus.paymentPending ? l.paymentTimer : l.reservationTimer,
          expiredLabel: l.reservationExpired,
          onExpired: onExpired,
        ),
      ],
    ]);
  }
}

class _Section extends StatelessWidget {
  const _Section({required this.title, required this.child, this.subtitle});

  final String title;
  final String? subtitle;
  final Widget child;

  @override
  Widget build(BuildContext context) => Card(
        child: Padding(
          padding: const EdgeInsets.all(22),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(title, style: Theme.of(context).textTheme.titleLarge),
            if (subtitle != null) ...[
              const SizedBox(height: 6),
              Text(subtitle!, style: const TextStyle(color: Tokens.textSecondary)),
            ],
            const SizedBox(height: 18),
            child,
          ]),
        ),
      );
}

class TicketsStep extends StatefulWidget {
  const TicketsStep({super.key, required this.order, required this.onConfirm, required this.onCancel});

  final Order order;
  final Future<void> Function(Map<String, String>) onConfirm;
  final VoidCallback onCancel;

  @override
  State<TicketsStep> createState() => _TicketsStepState();
}

class _TicketsStepState extends State<TicketsStep> {
  late final Map<String, String> _types = {
    for (final seat in widget.order.seats)
      seat: widget.order.items.where((i) => i.seat == seat).map((i) => i.ticketType).firstOrNull ??
          (widget.order.ticketTypes.isEmpty ? '' : widget.order.ticketTypes.first.code),
  };

  double get _total => _types.values
      .map((code) => widget.order.ticketTypes.where((t) => t.code == code).map((t) => t.price).firstOrNull ?? 0)
      .fold(0, (a, b) => a + b);

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return _Section(
      title: l.stepTickets,
      subtitle: l.stepTicketsHint,
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        for (final seat in widget.order.seats)
          Padding(
            padding: const EdgeInsets.only(bottom: 12),
            child: Row(children: [
              SizedBox(width: 110, child: Text(l.seatLabel(seat), style: const TextStyle(fontWeight: FontWeight.w600))),
              Expanded(
                child: DropdownButtonFormField<String>(
                  key: ValueKey('type-$seat'),
                  value: _types[seat]!.isEmpty ? null : _types[seat],
                  items: [
                    for (final t in widget.order.ticketTypes)
                      DropdownMenuItem(value: t.code, child: Text('${t.label} · ${formatMoney(t.price)}')),
                  ],
                  onChanged: (value) => setState(() => _types[seat] = value ?? ''),
                ),
              ),
            ]),
          ),
        const Divider(height: 28),
        Row(children: [
          Text(l.total, style: const TextStyle(fontSize: 16)),
          const Spacer(),
          Text(formatMoney(_total), style: Theme.of(context).textTheme.headlineSmall?.copyWith(color: Tokens.accent)),
        ]),
        const SizedBox(height: 18),
        Wrap(alignment: WrapAlignment.end, spacing: 12, runSpacing: 12, children: [
          OutlinedButton(onPressed: widget.onCancel, child: Text(l.cancelOrder)),
          FilledButton(
            key: const ValueKey('confirm-order'),
            onPressed: _types.values.any((v) => v.isEmpty) ? null : () => widget.onConfirm(Map.of(_types)),
            child: Text(l.confirmOrder),
          ),
        ]),
      ]),
    );
  }
}

class _Items extends StatelessWidget {
  const _Items({required this.order});

  final Order order;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    String label(String code) => order.ticketTypes.where((t) => t.code == code).map((t) => t.label).firstOrNull ?? code;
    return Column(children: [
      for (final item in order.items)
        Padding(
          padding: const EdgeInsets.only(bottom: 8),
          child: Row(children: [
            Expanded(
              child: Text.rich(TextSpan(children: [
                TextSpan(text: l.seatLabel(item.seat)),
                TextSpan(text: '   ${label(item.ticketType)}', style: const TextStyle(color: Tokens.textSecondary)),
              ])),
            ),
            const SizedBox(width: 12),
            Text(formatMoney(item.price)),
          ]),
        ),
      if (order.total != null) ...[
        const Divider(height: 24),
        Row(children: [
          Text(l.total, style: const TextStyle(fontSize: 16)),
          const Spacer(),
          Text(formatMoney(order.total!),
              style: Theme.of(context).textTheme.headlineSmall?.copyWith(color: Tokens.accent)),
        ]),
      ],
    ]);
  }
}

class PaymentStep extends StatefulWidget {
  const PaymentStep({super.key, required this.order, required this.onPay, required this.onCancel});

  final Order order;
  final ValueChanged<String> onPay;
  final VoidCallback onCancel;

  @override
  State<PaymentStep> createState() => _PaymentStepState();
}

class _PaymentStepState extends State<PaymentStep> {
  String _method = 'PIX';

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    Widget option(String method, String label, IconData icon) {
      final selected = _method == method;
      return InkWell(
        key: ValueKey('method-$method'),
        borderRadius: BorderRadius.circular(Tokens.radius),
        onTap: () => setState(() => _method = method),
        child: Container(
          width: 220,
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            color: selected ? Tokens.secondary.withOpacity(0.15) : Tokens.surfaceHigh,
            borderRadius: BorderRadius.circular(Tokens.radius),
            border: Border.all(color: selected ? Tokens.secondary : Colors.transparent, width: 1.5),
          ),
          child: Row(children: [
            Icon(icon, color: selected ? Tokens.secondary : Tokens.textSecondary),
            const SizedBox(width: 12),
            Flexible(child: Text(label, style: const TextStyle(fontWeight: FontWeight.w600))),
          ]),
        ),
      );
    }

    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      _Section(title: l.stepTickets, child: _Items(order: widget.order)),
      const SizedBox(height: 16),
      _Section(
        title: l.stepPayment,
        subtitle: l.paymentHint,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Wrap(spacing: 12, runSpacing: 12, children: [
            option('PIX', l.payPix, Icons.qr_code_2_rounded),
            option('CREDIT_CARD', l.payCard, Icons.credit_card_rounded),
            option('DEBIT_CARD', l.payDebit, Icons.account_balance_wallet_rounded),
          ]),
          const SizedBox(height: 20),
          Wrap(alignment: WrapAlignment.end, spacing: 12, runSpacing: 12, children: [
            OutlinedButton(onPressed: widget.onCancel, child: Text(l.cancelOrder)),
            FilledButton(key: const ValueKey('pay'), onPressed: () => widget.onPay(_method), child: Text(l.payNow)),
          ]),
        ]),
      ),
    ]);
  }
}

class ChargeStep extends StatelessWidget {
  const ChargeStep({super.key, required this.order});

  final Order order;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final charge = order.charge;
    final waiting = Row(children: [
      const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2, color: Tokens.accent)),
      const SizedBox(width: 12),
      Expanded(child: Text(l.waitingPayment, style: const TextStyle(color: Tokens.textSecondary))),
    ]);
    if (charge == null) return waiting;
    if (charge.isPix && charge.pixQrCode != null) {
      return _Section(
        title: l.pixTitle,
        subtitle: l.pixHint,
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(Tokens.radius)),
            child: QrImageView(data: charge.pixQrCode!, size: 220, backgroundColor: Colors.white),
          ),
          const SizedBox(height: 14),
          SelectableText(charge.pixQrCode!, style: const TextStyle(color: Tokens.textSecondary, fontSize: 13)),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            icon: const Icon(Icons.copy_rounded),
            label: Text(l.pixCopy),
            onPressed: () async {
              await Clipboard.setData(ClipboardData(text: charge.pixQrCode!));
              if (context.mounted) showInfo(context, l.pixCopied);
            },
          ),
          const SizedBox(height: 20),
          waiting,
        ]),
      );
    }
    final debit = charge.method == 'DEBIT_CARD';
    return _Section(
      title: debit ? l.debitTitle : l.cardTitle,
      subtitle: debit ? l.debitHint : l.cardHint,
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        FilledButton.icon(
          key: const ValueKey('open-checkout'),
          icon: const Icon(Icons.open_in_new_rounded),
          label: Text(l.cardOpen),
          onPressed: charge.checkoutUrl == null
              ? null
              : () => launchUrl(Uri.parse(charge.checkoutUrl!), webOnlyWindowName: '_blank'),
        ),
        const SizedBox(height: 20),
        waiting,
      ]),
    );
  }
}

class PaidStep extends StatelessWidget {
  const PaidStep({super.key, required this.order, required this.onCancel});

  final Order order;
  final VoidCallback onCancel;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Container(
        padding: const EdgeInsets.all(22),
        decoration: BoxDecoration(
          color: Tokens.success.withOpacity(0.12),
          borderRadius: BorderRadius.circular(Tokens.radius),
          border: Border.all(color: Tokens.success.withOpacity(0.5)),
        ),
        child: Row(children: [
          const Icon(Icons.check_circle_rounded, color: Tokens.success, size: 36),
          const SizedBox(width: 16),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(l.paidTitle, style: Theme.of(context).textTheme.titleLarge),
              Text(l.paidBody, style: const TextStyle(color: Tokens.textSecondary)),
            ]),
          ),
        ]),
      ),
      const SizedBox(height: 16),
      _Section(
        title: l.ticketsTitle,
        child: Wrap(
            spacing: 14,
            runSpacing: 14,
            children: [for (final t in order.tickets) TicketCard(ticket: t, order: order)]),
      ),
      const SizedBox(height: 16),
      _Section(title: l.stepTickets, child: _Items(order: order)),
      const SizedBox(height: 12),
      _InvoiceLine(order: order),
      NowBuilder(builder: (context, now) {
        final left = cancelTimeLeft(order, now);
        if (left == null) return const SizedBox.shrink();
        return Padding(
          padding: const EdgeInsets.only(top: 20),
          child: Wrap(spacing: 16, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
            OutlinedButton.icon(
              key: const ValueKey('cancel-paid'),
              icon: const Icon(Icons.undo_rounded),
              label: Text(l.cancelPaid),
              onPressed: onCancel,
            ),
            Text(l.cancelPaidLeft(formatCountdown(left)), style: const TextStyle(color: Tokens.textSecondary)),
          ]),
        );
      }),
    ]);
  }
}

class TicketCard extends StatelessWidget {
  const TicketCard({super.key, required this.ticket, required this.order});

  final Ticket ticket;
  final Order order;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Container(
      width: 300,
      decoration: BoxDecoration(
        gradient: Tokens.highlight,
        borderRadius: BorderRadius.circular(Tokens.radius),
      ),
      child: Row(children: [
        Expanded(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(ticket.seat, style: Theme.of(context).textTheme.headlineMedium),
              Text(order.movieTitle, maxLines: 1, overflow: TextOverflow.ellipsis),
              const SizedBox(height: 8),
              Text(l.ticketCode(ticket.code),
                  style: const TextStyle(fontSize: 12, fontFeatures: [FontFeature.tabularFigures()])),
            ]),
          ),
        ),
        Container(width: 2, height: 90, color: Tokens.background.withOpacity(0.5)),
        const Padding(
          padding: EdgeInsets.symmetric(horizontal: 14),
          child: Icon(Icons.confirmation_number_rounded, size: 30),
        ),
      ]),
    );
  }
}

class _InvoiceLine extends StatelessWidget {
  const _InvoiceLine({required this.order});

  final Order order;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final (String text, Color color) = order.invoiceNumber != null
        ? (l.invoice(order.invoiceNumber!), Tokens.textSecondary)
        : order.invoiceOverdue
            ? (l.invoiceOverdue, Tokens.warning)
            : (l.invoicePending, Tokens.textSecondary);
    return Row(children: [
      Icon(Icons.receipt_long_rounded, color: color, size: 18),
      const SizedBox(width: 8),
      Expanded(child: Text(text, style: TextStyle(color: color))),
    ]);
  }
}

class ClosedStep extends StatelessWidget {
  const ClosedStep({super.key, required this.order});

  final Order order;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final lines = <(IconData, String, Color)>[
      if (order.cancelReason != null)
        (Icons.info_outline_rounded, cancelReasonLabel(l, order.cancelReason), Tokens.textPrimary),
      if (order.customerCancelReason != null)
        (Icons.chat_bubble_outline_rounded, customerReasonLabel(l, order.customerCancelReason!), Tokens.textSecondary),
      if (order.lateChargeAt != null) (Icons.schedule_rounded, l.lateCharge, Tokens.warning),
      if (order.refundRequestedAt != null)
        order.refundedAt == null
            ? (Icons.hourglass_top_rounded, l.refundPending, Tokens.warning)
            : (Icons.check_circle_outline_rounded, l.refundDone(formatDate(order.refundedAt!)), Tokens.success),
      if (order.invoiceCanceledAt != null) (Icons.receipt_long_rounded, l.invoiceCanceled, Tokens.textSecondary),
    ];
    return _Section(
      title: statusLabel(l, order.statusName),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        for (final (icon, text, color) in lines)
          Padding(
            padding: const EdgeInsets.only(bottom: 10),
            child: Row(children: [
              Icon(icon, color: color, size: 20),
              const SizedBox(width: 10),
              Expanded(child: Text(text, style: TextStyle(color: color))),
            ]),
          ),
        if (order.items.isNotEmpty) ...[const SizedBox(height: 8), _Items(order: order)],
      ]),
    );
  }
}

/// Reason (list) and comment (required with OTHER) to cancel a paid order; pops (reason, comment).
class CancelPaidDialog extends StatefulWidget {
  const CancelPaidDialog({super.key});

  @override
  State<CancelPaidDialog> createState() => _CancelPaidDialogState();
}

class _CancelPaidDialogState extends State<CancelPaidDialog> {
  String? _reason;
  final _comment = TextEditingController();
  bool _tried = false;

  @override
  void dispose() {
    _comment.dispose();
    super.dispose();
  }

  bool get _commentMissing => _reason == 'OTHER' && _comment.text.trim().isEmpty;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(l.cancelPaidTitle),
      content: SizedBox(
        width: 460,
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Text(l.cancelPaidBody),
          const SizedBox(height: 16),
          DropdownButtonFormField<String>(
            key: const ValueKey('cancel-reason'),
            value: _reason,
            decoration: InputDecoration(labelText: l.cancelReasonLabel),
            items: [
              for (final reason in cancelReasons)
                DropdownMenuItem(value: reason, child: Text(customerReasonLabel(l, reason))),
            ],
            onChanged: (value) => setState(() => _reason = value),
          ),
          const SizedBox(height: 12),
          TextField(
            key: const ValueKey('cancel-comment'),
            controller: _comment,
            maxLength: 300,
            maxLines: 3,
            onChanged: (_) => setState(() {}),
            decoration: InputDecoration(
              labelText: l.cancelCommentLabel,
              errorText: _tried && _commentMissing ? l.cancelCommentRequired : null,
            ),
          ),
        ]),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(l.back)),
        FilledButton(
          key: const ValueKey('cancel-paid-confirm'),
          onPressed: _reason == null
              ? null
              : () {
                  setState(() => _tried = true);
                  if (_commentMissing) return;
                  Navigator.pop(context, (_reason!, _comment.text.trim()));
                },
          child: Text(l.cancelPaidConfirm),
        ),
      ],
    );
  }
}
