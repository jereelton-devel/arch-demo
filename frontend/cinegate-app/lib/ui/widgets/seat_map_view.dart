import 'package:flutter/material.dart';

import '../../domain/seat_map.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../theme/tokens.dart';

/// Seat map of the room: the screen on top, one row per letter, each state with color and icon (not only color).
/// Kept apart so the real room layout of spec 009 can replace the grid.
class SeatMapView extends StatelessWidget {
  const SeatMapView({super.key, required this.seats, required this.selected, required this.onToggle});

  final List<Seat> seats;
  final Set<String> selected;
  final ValueChanged<Seat> onToggle;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final grid = SeatGrid.of(seats);
    return LayoutBuilder(builder: (context, constraints) {
      final size = ((constraints.maxWidth - 60) / (grid.columns + 1)).clamp(22.0, 40.0);
      return Column(children: [
        _Screen(label: l.screen),
        const SizedBox(height: 28),
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Column(children: [
            for (final row in grid.rows)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 3),
                child: Row(mainAxisSize: MainAxisSize.min, children: [
                  SizedBox(width: 28, child: Text(row, style: const TextStyle(color: Tokens.textSecondary))),
                  for (var n = 1; n <= grid.columns; n++)
                    Padding(
                      padding: const EdgeInsets.all(3),
                      child: grid.at(row, n) == null
                          ? SizedBox(width: size, height: size)
                          : SeatTile(
                              seat: grid.at(row, n)!,
                              size: size,
                              selected: selected.contains(grid.at(row, n)!.code),
                              onTap: () => onToggle(grid.at(row, n)!),
                            ),
                    ),
                  SizedBox(
                      width: 28,
                      child:
                          Text(row, textAlign: TextAlign.right, style: const TextStyle(color: Tokens.textSecondary))),
                ]),
              ),
          ]),
        ),
        const SizedBox(height: 20),
        Wrap(spacing: 16, runSpacing: 8, alignment: WrapAlignment.center, children: [
          _Legend(color: Tokens.seatFree, border: Tokens.secondary, label: l.seatLegendFree),
          _Legend(color: Tokens.accent, label: l.seatLegendSelected, icon: Icons.check_rounded),
          _Legend(color: Tokens.seatTaken, label: l.seatLegendTaken, icon: Icons.lock_clock_rounded),
          _Legend(color: Tokens.seatSold, label: l.seatLegendSold, icon: Icons.close_rounded),
          _Legend(
              color: Tokens.seatFree,
              border: Tokens.info,
              label: l.seatLegendAccessible,
              icon: Icons.accessible_rounded),
        ]),
      ]);
    });
  }
}

class SeatTile extends StatelessWidget {
  const SeatTile({super.key, required this.seat, required this.size, required this.selected, required this.onTap});

  final Seat seat;
  final double size;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final accessible = seat.kind != SeatKind.standard;
    final (Color fill, Color? border, IconData? icon, Color iconColor) = switch (seat.status) {
      SeatStatus.sold => (Tokens.seatSold, null, Icons.close_rounded, Tokens.primary),
      SeatStatus.reserved => (Tokens.seatTaken, null, Icons.lock_clock_rounded, Tokens.textSecondary),
      SeatStatus.available when selected => (Tokens.accent, null, Icons.check_rounded, Tokens.onBright),
      SeatStatus.available => (
          Tokens.seatFree,
          accessible ? Tokens.info : Tokens.secondary,
          accessible ? (seat.kind == SeatKind.wheelchair ? Icons.accessible_rounded : Icons.person_rounded) : null,
          Tokens.info,
        ),
    };
    final l = AppLocalizations.of(context);
    final state = switch (seat.status) {
      SeatStatus.sold => l.seatLegendSold,
      SeatStatus.reserved => l.seatLegendTaken,
      SeatStatus.available when selected => l.seatLegendSelected,
      SeatStatus.available => accessible ? l.seatLegendAccessible : l.seatLegendFree,
    };
    /*one node per seat for the screen readers (code and state), not merged into the room*/
    return Semantics(
      container: true,
      excludeSemantics: true,
      label: '${seat.code}, $state',
      selected: selected,
      button: true,
      enabled: seat.isFree,
      onTap: seat.isFree ? onTap : null,
      child: Tooltip(
        message: seat.code,
        child: InkWell(
          key: ValueKey('seat-${seat.code}'),
          borderRadius: BorderRadius.circular(8),
          onTap: seat.isFree ? onTap : null,
          child: Container(
            width: size,
            height: size,
            decoration: BoxDecoration(
              color: fill,
              borderRadius: const BorderRadius.vertical(top: Radius.circular(10), bottom: Radius.circular(5)),
              border: border == null ? null : Border.all(color: border, width: 1.4),
            ),
            child: icon == null ? null : Icon(icon, size: size * 0.55, color: iconColor),
          ),
        ),
      ),
    );
  }
}

class _Screen extends StatelessWidget {
  const _Screen({required this.label});

  final String label;

  @override
  Widget build(BuildContext context) => Column(children: [
        Container(
          height: 8,
          margin: const EdgeInsets.symmetric(horizontal: 40),
          decoration: BoxDecoration(
            borderRadius: const BorderRadius.vertical(top: Radius.circular(40)),
            gradient: LinearGradient(colors: [
              Tokens.textPrimary.withOpacity(0.05),
              Tokens.textPrimary.withOpacity(0.6),
              Tokens.textPrimary.withOpacity(0.05),
            ]),
            boxShadow: [BoxShadow(color: Tokens.textPrimary.withOpacity(0.2), blurRadius: 24, spreadRadius: 2)],
          ),
        ),
        const SizedBox(height: 6),
        Text(label, style: const TextStyle(color: Tokens.textSecondary, letterSpacing: 6, fontSize: 12)),
      ]);
}

class _Legend extends StatelessWidget {
  const _Legend({required this.color, required this.label, this.border, this.icon});

  final Color color;
  final Color? border;
  final String label;
  final IconData? icon;

  @override
  Widget build(BuildContext context) => Row(mainAxisSize: MainAxisSize.min, children: [
        Container(
          width: 18,
          height: 18,
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(5),
            border: border == null ? null : Border.all(color: border!),
          ),
          child: icon == null ? null : Icon(icon, size: 12, color: Tokens.textPrimary),
        ),
        const SizedBox(width: 6),
        Text(label, style: const TextStyle(fontSize: 13, color: Tokens.textSecondary)),
      ]);
}
