import 'package:flutter/material.dart';

import '../../domain/formats.dart';
import '../../theme/tokens.dart';
import 'now_builder.dart';

/// Golden countdown of the reservation (red in the last minute); [onExpired] once when it reaches zero.
class CountdownBar extends StatefulWidget {
  const CountdownBar({super.key, required this.deadline, required this.label, this.onExpired, this.expiredLabel});

  final DateTime deadline;
  final String Function(String time) label;
  final String? expiredLabel;
  final VoidCallback? onExpired;

  @override
  State<CountdownBar> createState() => _CountdownBarState();
}

class _CountdownBarState extends State<CountdownBar> {
  bool _fired = false;

  @override
  Widget build(BuildContext context) => NowBuilder(builder: (context, now) {
        final left = widget.deadline.difference(now);
        final expired = left <= Duration.zero;
        if (expired && !_fired) {
          _fired = true;
          WidgetsBinding.instance.addPostFrameCallback((_) => widget.onExpired?.call());
        }
        final color = left.inSeconds <= 60 ? Tokens.error : Tokens.accent;
        return Container(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          decoration: BoxDecoration(
            color: color.withOpacity(0.12),
            borderRadius: BorderRadius.circular(Tokens.radius),
            border: Border.all(color: color.withOpacity(0.5)),
          ),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            Icon(Icons.timer_outlined, color: color, size: 20),
            const SizedBox(width: 8),
            Text(
              expired ? (widget.expiredLabel ?? '00:00') : widget.label(formatCountdown(left)),
              style: TextStyle(
                  color: color, fontWeight: FontWeight.w600, fontFeatures: const [FontFeature.tabularFigures()]),
            ),
          ]),
        );
      });
}
