import 'package:flutter/material.dart';
import 'package:flutter_markdown/flutter_markdown.dart';

import '../../l10n_gen.dart';
import '../../models/account.dart';
import '../../theme/tokens.dart';

/// Terms of use (markdown of CINEGATE-USERS) in a dialog.
Future<void> showTermsDialog(BuildContext context, Terms terms) => showDialog<void>(
      context: context,
      builder: (context) {
        final l = AppLocalizations.of(context);
        return AlertDialog(
          title: Text(l.termsTitle(terms.version)),
          content: SizedBox(
            width: 640,
            height: 480,
            child: Markdown(
              data: terms.content,
              padding: EdgeInsets.zero,
              styleSheet: MarkdownStyleSheet.fromTheme(Theme.of(context)).copyWith(
                blockquoteDecoration: BoxDecoration(
                  color: Tokens.surfaceHigh,
                  borderRadius: BorderRadius.circular(8),
                ),
              ),
            ),
          ),
          actions: [TextButton(onPressed: () => Navigator.of(context).pop(), child: Text(l.close))],
        );
      },
    );
