import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../l10n_gen.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import '../messages.dart';
import 'logo.dart';
import 'terms_view.dart';

/// Footer of every page: the brand, the menu, the account links, the terms of use and the demonstration notice.
class AppFooter extends StatelessWidget {
  const AppFooter({super.key});

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final loggedIn = context.watch<Session>().isLoggedIn;
    final narrow = MediaQuery.sizeOf(context).width < 640;

    final brand = Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      const CineGateLogo(size: 26),
      const SizedBox(height: 12),
      Text(l.footerTagline, style: const TextStyle(color: Tokens.textSecondary, height: 1.4)),
    ]);
    final columns = [
      _FooterColumn(title: l.footerBrowse, links: [
        _FooterLink(l.navShowtimes, () => context.go('/')),
        _FooterLink(l.navCinemas, () => context.go('/cinemas')),
        _FooterLink(l.navCities, () => context.go('/cities')),
        _FooterLink(l.navPrices, () => context.go('/prices')),
      ]),
      _FooterColumn(title: l.footerAccount, links: [
        if (loggedIn) ...[
          _FooterLink(l.navOrders, () => context.go('/orders')),
          _FooterLink(l.navProfile, () => context.go('/profile')),
        ] else ...[
          _FooterLink(l.navLogin, () => context.go('/login')),
          _FooterLink(l.footerSignUp, () => context.go('/sign-up')),
        ],
      ]),
      _FooterColumn(title: l.footerInstitutional, links: [
        _FooterLink(l.footerTerms, () => _openTerms(context)),
      ]),
    ];

    return Container(
      key: const ValueKey('app-footer'),
      width: double.infinity,
      decoration: const BoxDecoration(
        color: Tokens.surface,
        border: Border(top: BorderSide(color: Tokens.divider)),
      ),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: Tokens.maxContentWidth),
          child: Padding(
            padding: EdgeInsets.symmetric(horizontal: narrow ? 16 : 24, vertical: 32),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              if (narrow) ...[
                brand,
                const SizedBox(height: 24),
                Wrap(spacing: 40, runSpacing: 24, children: columns),
              ] else
                Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Expanded(flex: 2, child: Padding(padding: const EdgeInsets.only(right: 48), child: brand)),
                  for (final column in columns) Expanded(child: column),
                ]),
              const SizedBox(height: 28),
              const Divider(height: 1, color: Tokens.divider),
              const SizedBox(height: 16),
              Text(l.footerCopyright("${DateTime.now().year}"),
                  style: const TextStyle(color: Tokens.textSecondary, fontSize: 13)),
              const SizedBox(height: 4),
              Text(l.footerDemoNotice, style: const TextStyle(color: Tokens.textSecondary, fontSize: 12, height: 1.4)),
            ]),
          ),
        ),
      ),
    );
  }

  Future<void> _openTerms(BuildContext context) async {
    final messenger = ScaffoldMessenger.of(context);
    final l = AppLocalizations.of(context);
    try {
      final terms = await context.read<AppServices>().api.terms();
      if (context.mounted) await showTermsDialog(context, terms);
    } catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(errorMessage(l, e))));
    }
  }
}

class _FooterColumn extends StatelessWidget {
  const _FooterColumn({required this.title, required this.links});

  final String title;
  final List<_FooterLink> links;

  @override
  Widget build(BuildContext context) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(title.toUpperCase(),
            style: const TextStyle(
                fontFamily: Tokens.display, fontSize: 18, letterSpacing: 1.2, color: Tokens.textPrimary)),
        const SizedBox(height: 8),
        ...links,
      ]);
}

class _FooterLink extends StatelessWidget {
  const _FooterLink(this.label, this.onTap);

  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => TextButton(
        style: TextButton.styleFrom(
          foregroundColor: Tokens.textSecondary,
          padding: const EdgeInsets.symmetric(vertical: 6),
          minimumSize: Size.zero,
          tapTargetSize: MaterialTapTargetSize.shrinkWrap,
          alignment: Alignment.centerLeft,
        ),
        onPressed: onTap,
        child: Text(label),
      );
}
