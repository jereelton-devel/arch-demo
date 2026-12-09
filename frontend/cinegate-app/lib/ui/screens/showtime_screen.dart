import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../domain/ids.dart';
import '../../domain/sales_window.dart';
import '../../domain/seat_map.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/status_chip.dart';
import '../widgets/seat_map_view.dart';
import 'late_entry_dialog.dart';

/// Seat map of a showtime and the reservation (login first; late entry accepted when the film already started).
class ShowtimeScreen extends StatefulWidget {
  const ShowtimeScreen({super.key, required this.partnerId, required this.showtimeId, this.initialSeats = const []});

  final String partnerId;
  final String showtimeId;

  /// Seats chosen before the login (back from it with ?seats=A1,A2).
  final List<String> initialSeats;

  @override
  State<ShowtimeScreen> createState() => _ShowtimeScreenState();
}

class _ShowtimeScreenState extends State<ShowtimeScreen> {
  late Future<Showtime> _future = _load();
  late final Set<String> _selected = widget.initialSeats.take(maxSeatsPerOrder).toSet();
  String _idempotencyKey = uuidV4();
  bool _busy = false;

  Future<Showtime> _load() => context.read<AppServices>().api.showtime(widget.partnerId, widget.showtimeId);

  void _toggle(Seat seat) {
    final l = AppLocalizations.of(context);
    setState(() {
      if (_selected.contains(seat.code)) {
        _selected.remove(seat.code);
      } else if (_selected.length >= maxSeatsPerOrder) {
        showInfo(context, l.seatLimit(maxSeatsPerOrder));
      } else {
        _selected.add(seat.code);
      }
      _idempotencyKey = uuidV4();
    });
  }

  Future<void> _reserve(Showtime showtime) async {
    final services = context.read<AppServices>();
    if (!context.read<Session>().isLoggedIn) {
      /*the chosen seats come back with the customer after the login*/
      final back = GoRouterState.of(context)
          .uri
          .replace(queryParameters: {'seats': (_selected.toList()..sort(compareSeatCodes)).join(',')});
      context.go('/login?from=${Uri.encodeComponent(back.toString())}');
      return;
    }
    var lateAccepted = false;
    if (saleStateOf(showtime, services.now()) == SaleState.lateSale) {
      lateAccepted = await showLateEntryDialog(context, minutesSinceStart(showtime, services.now()));
      if (!lateAccepted || !mounted) return;
    }
    setState(() => _busy = true);
    try {
      final ordered = _selected.toList()..sort(compareSeatCodes);
      final order = await services.api.reserve(
        partnerId: showtime.partnerId,
        showtimeId: showtime.id,
        seats: ordered,
        lateEntryAccepted: lateAccepted,
        idempotencyKey: _idempotencyKey,
      );
      if (mounted) context.go('/orders/${order.id}');
    } catch (e) {
      if (!mounted) return;
      showError(context, e);
      setState(() {
        _selected.clear();
        _idempotencyKey = uuidV4();
        _future = _load();
      });
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final loggedIn = context.watch<Session>().isLoggedIn;
    return FutureBuilder<Showtime>(
      future: _future,
      builder: (context, snapshot) {
        final showtime = snapshot.data;
        return AppShell(
          bottom: showtime == null
              ? null
              : _ReserveBar(
                  count: _selected.length,
                  label: loggedIn ? l.reserveSeats : l.loginToReserve,
                  busy: _busy,
                  onPressed: _selected.isEmpty ? null : () => _reserve(showtime),
                ),
          child: AsyncView<Showtime>(
            future: _future,
            onRetry: () => setState(() => _future = _load()),
            builder: (context, showtime) => _ShowtimeBody(
              showtime: showtime,
              selected: _selected,
              onToggle: _toggle,
            ),
          ),
        );
      },
    );
  }
}

class _ShowtimeBody extends StatelessWidget {
  const _ShowtimeBody({required this.showtime, required this.selected, required this.onToggle});

  final Showtime showtime;
  final Set<String> selected;
  final ValueChanged<Seat> onToggle;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final now = context.read<AppServices>().now();
    final state = saleStateOf(showtime, now);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      TextButton.icon(
        onPressed: () => context.go('/'),
        icon: const Icon(Icons.arrow_back_rounded),
        label: Text(l.back),
      ),
      const SizedBox(height: 8),
      Text(showtime.movieTitle, style: Theme.of(context).textTheme.headlineMedium),
      const SizedBox(height: 6),
      Wrap(spacing: 12, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        Text('${formatDateTime(showtime.startsAt)} · ${showtime.room}',
            style: const TextStyle(color: Tokens.textSecondary)),
        if (state == SaleState.lateSale)
          InfoBadge(
              label: l.badgeStarted(minutesSinceStart(showtime, now)),
              color: Tokens.warning,
              icon: Icons.schedule_rounded),
        if (state == SaleState.closed) InfoBadge(label: l.badgeClosed, color: Tokens.textSecondary),
      ]),
      if (state == SaleState.lateSale && freeRatio(showtime.seats) < lateSaleMinFreeRatio) ...[
        const SizedBox(height: 12),
        Text(l.lateRoomTooFull, style: const TextStyle(color: Tokens.warning)),
      ],
      const SizedBox(height: 28),
      Card(
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: SeatMapView(seats: showtime.seats, selected: selected, onToggle: onToggle),
        ),
      ),
      const SizedBox(height: 16),
      Wrap(spacing: 8, runSpacing: 8, children: [
        for (final t in showtime.ticketTypes)
          Chip(label: Text('${t.label} · ${formatMoney(t.price)}', style: const TextStyle(fontSize: 13))),
      ]),
    ]);
  }
}

class _ReserveBar extends StatelessWidget {
  const _ReserveBar({required this.count, required this.label, required this.busy, required this.onPressed});

  final int count;
  final String label;
  final bool busy;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Container(
      color: Tokens.surface,
      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 14),
      child: SafeArea(
        child: Row(children: [
          Expanded(child: Text(l.seatsSelected(count))),
          FilledButton(
            key: const ValueKey('reserve'),
            onPressed: busy ? null : onPressed,
            child: busy
                ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : Text(label),
          ),
        ]),
      ),
    );
  }
}
