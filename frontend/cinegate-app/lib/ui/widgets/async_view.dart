import 'package:flutter/material.dart';

import '../../l10n_gen.dart';
import '../../theme/tokens.dart';
import '../messages.dart';

/// Loading, error (with retry) and data of a future.
class AsyncView<T> extends StatelessWidget {
  const AsyncView({super.key, required this.future, required this.builder, this.onRetry});

  final Future<T>? future;
  final Widget Function(BuildContext context, T data) builder;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) => FutureBuilder<T>(
        future: future,
        builder: (context, snapshot) {
          if (snapshot.hasError) {
            return ErrorPanel(error: snapshot.error!, onRetry: onRetry);
          }
          if (snapshot.connectionState != ConnectionState.done) {
            return const Padding(
              padding: EdgeInsets.all(48),
              child: Center(child: CircularProgressIndicator(color: Tokens.accent)),
            );
          }
          return builder(context, snapshot.data as T);
        },
      );
}

class ErrorPanel extends StatelessWidget {
  const ErrorPanel({super.key, required this.error, this.onRetry});

  final Object error;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.all(32),
      child: Column(children: [
        const Icon(Icons.error_outline_rounded, color: Tokens.error, size: 40),
        const SizedBox(height: 12),
        Text(errorMessage(l, error), textAlign: TextAlign.center),
        if (onRetry != null) ...[
          const SizedBox(height: 16),
          OutlinedButton(onPressed: onRetry, child: Text(l.retry)),
        ],
      ]),
    );
  }
}

/// Shows a platform error in a snack bar.
void showError(BuildContext context, Object error) {
  final l = AppLocalizations.of(context);
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(
    content: Row(children: [
      const Icon(Icons.error_outline_rounded, color: Tokens.error),
      const SizedBox(width: 12),
      Expanded(child: Text(errorMessage(l, error))),
    ]),
  ));
}

void showInfo(BuildContext context, String message) =>
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
