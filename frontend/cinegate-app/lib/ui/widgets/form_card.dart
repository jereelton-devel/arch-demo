import 'package:flutter/material.dart';

/// Narrow centered card for the account forms.
class FormCard extends StatelessWidget {
  const FormCard({super.key, required this.title, required this.child, this.subtitle, this.maxWidth = 480});

  final String title;
  final String? subtitle;
  final Widget child;
  final double maxWidth;

  @override
  Widget build(BuildContext context) => Center(
        child: ConstrainedBox(
          constraints: BoxConstraints(maxWidth: maxWidth),
          child: Card(
            child: Padding(
              padding: const EdgeInsets.all(28),
              child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                Text(title, style: Theme.of(context).textTheme.headlineMedium),
                if (subtitle != null) ...[
                  const SizedBox(height: 6),
                  Text(subtitle!, style: Theme.of(context).textTheme.bodySmall),
                ],
                const SizedBox(height: 24),
                child,
              ]),
            ),
          ),
        ),
      );
}
