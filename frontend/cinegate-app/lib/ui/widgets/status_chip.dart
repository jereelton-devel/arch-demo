import 'package:flutter/material.dart';

import '../../l10n_gen.dart';
import '../../models/order.dart';
import '../../theme/tokens.dart';
import '../messages.dart';

/// Order status with the state color of the identity.
class StatusChip extends StatelessWidget {
  const StatusChip({super.key, required this.order});

  final Order order;

  static Color colorOf(OrderStatus status) => switch (status) {
        OrderStatus.reserved || OrderStatus.confirmed => Tokens.secondary,
        OrderStatus.paymentPending => Tokens.accent,
        OrderStatus.paid => Tokens.success,
        _ => Tokens.textSecondary,
      };

  @override
  Widget build(BuildContext context) {
    final color = colorOf(order.status);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
      decoration: BoxDecoration(
        color: color.withOpacity(0.16),
        borderRadius: BorderRadius.circular(999),
        border: Border.all(color: color.withOpacity(0.6)),
      ),
      child: Text(statusLabel(AppLocalizations.of(context), order.statusName),
          style: TextStyle(color: color, fontWeight: FontWeight.w600, fontSize: 13)),
    );
  }
}

/// Small colored label (badges of the showtime card).
class InfoBadge extends StatelessWidget {
  const InfoBadge({super.key, required this.label, required this.color, this.icon});

  final String label;
  final Color color;
  final IconData? icon;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        decoration: BoxDecoration(color: color.withOpacity(0.18), borderRadius: BorderRadius.circular(999)),
        child: Row(mainAxisSize: MainAxisSize.min, children: [
          if (icon != null) ...[Icon(icon, size: 14, color: color), const SizedBox(width: 4)],
          Flexible(
            child: Text(label,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(color: color, fontSize: 12, fontWeight: FontWeight.w600)),
          ),
        ]),
      );
}
