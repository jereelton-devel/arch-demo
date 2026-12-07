import 'package:flutter/material.dart';

import '../../l10n_gen.dart';
import '../../theme/tokens.dart';

/// The customer must say it knows the film already started (spec 033): true when accepted.
Future<bool> showLateEntryDialog(BuildContext context, int minutes) async =>
    await showDialog<bool>(context: context, builder: (_) => _LateEntryDialog(minutes: minutes)) ?? false;

class _LateEntryDialog extends StatefulWidget {
  const _LateEntryDialog({required this.minutes});

  final int minutes;

  @override
  State<_LateEntryDialog> createState() => _LateEntryDialogState();
}

class _LateEntryDialogState extends State<_LateEntryDialog> {
  bool _accepted = false;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AlertDialog(
      icon: const Icon(Icons.schedule_rounded, color: Tokens.warning, size: 36),
      title: Text(l.lateTitle),
      content: SizedBox(
        width: 460,
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(l.lateBody(widget.minutes)),
          const SizedBox(height: 16),
          CheckboxListTile(
            key: const ValueKey('late-accept'),
            value: _accepted,
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            activeColor: Tokens.primary,
            title: Text(l.lateAccept),
            onChanged: (value) => setState(() => _accepted = value ?? false),
          ),
        ]),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.of(context).pop(false), child: Text(l.cancel)),
        FilledButton(
          key: const ValueKey('late-confirm'),
          onPressed: _accepted ? () => Navigator.of(context).pop(true) : null,
          child: Text(l.lateConfirm),
        ),
      ],
    );
  }
}
