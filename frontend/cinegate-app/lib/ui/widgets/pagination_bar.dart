import 'package:flutter/material.dart';

import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../theme/tokens.dart';

/// "Anterior / 1 2 … 5 / Próxima" (spec 036, R9). Nothing when the list fits in one page. Changing the page goes back
/// to the top of the screen.
class PaginationBar extends StatelessWidget {
  const PaginationBar({super.key, required this.page, required this.pages, required this.onPage});

  final int page;
  final int pages;
  final ValueChanged<int> onPage;

  @override
  Widget build(BuildContext context) {
    if (pages <= 1) return const SizedBox.shrink();
    final l = AppLocalizations.of(context);
    /*the new page starts at the top of the screen, not where this bar was*/
    void go(int n) {
      Scrollable.maybeOf(context)?.position.jumpTo(0);
      onPage(n);
    }

    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 20),
      child: Semantics(
        label: l.pageOf(page, pages),
        child: SizedBox(
          width: double.infinity,
          child: Wrap(
            alignment: WrapAlignment.center,
            crossAxisAlignment: WrapCrossAlignment.center,
            spacing: 6,
            runSpacing: 6,
            children: [
              TextButton.icon(
                key: const ValueKey('page-previous'),
                onPressed: page > 1 ? () => go(page - 1) : null,
                icon: const Icon(Icons.chevron_left_rounded),
                label: Text(l.pagePrevious),
              ),
              for (final n in pageNumbers(page, pages))
                n == null
                    ? const Padding(padding: EdgeInsets.symmetric(horizontal: 4), child: Text('…'))
                    : Tooltip(
                        message: l.pageGoTo(n),
                        child: SizedBox(
                          width: 40,
                          height: 40,
                          child: TextButton(
                            key: ValueKey('page-$n'),
                            style: TextButton.styleFrom(
                              padding: EdgeInsets.zero,
                              backgroundColor: n == page ? Tokens.primary : null,
                              foregroundColor: n == page ? Colors.white : Tokens.textPrimary,
                              disabledForegroundColor: Colors.white,
                              disabledBackgroundColor: Tokens.primary,
                            ),
                            onPressed: n == page ? null : () => go(n),
                            child: Text('$n'),
                          ),
                        ),
                      ),
              TextButton.icon(
                key: const ValueKey('page-next'),
                onPressed: page < pages ? () => go(page + 1) : null,
                iconAlignment: IconAlignment.end,
                icon: const Icon(Icons.chevron_right_rounded),
                label: Text(l.pageNext),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
