import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../l10n_gen.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import 'logo.dart';

/// Page frame: top bar with the logo and the navigation, content centered up to the max width.
class AppShell extends StatelessWidget {
  const AppShell({super.key, required this.child, this.scroll = true, this.bottom});

  final Widget child;
  final bool scroll;

  /// Fixed bar at the bottom (e.g. the reservation timer and the main action).
  final Widget? bottom;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final session = context.watch<Session>();
    final narrow = MediaQuery.sizeOf(context).width < 640;
    Widget nav(String label, IconData icon, String path) => narrow
        ? IconButton(tooltip: label, icon: Icon(icon), onPressed: () => context.go(path))
        : TextButton.icon(
            icon: Icon(icon, size: 18),
            label: Text(label),
            style: TextButton.styleFrom(foregroundColor: Tokens.textPrimary),
            onPressed: () => context.go(path),
          );
    final content = Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: Tokens.maxContentWidth),
        child: Padding(padding: EdgeInsets.symmetric(horizontal: narrow ? 16 : 24, vertical: 24), child: child),
      ),
    );
    return Scaffold(
      appBar: AppBar(
        toolbarHeight: 64,
        titleSpacing: narrow ? 16 : 24,
        title: InkWell(onTap: () => context.go('/'), child: const CineGateLogo()),
        actions: [
          nav(l.navShowtimes, Icons.local_movies_rounded, '/'),
          if (session.isLoggedIn) ...[
            nav(l.navOrders, Icons.confirmation_number_rounded, '/orders'),
            nav(l.navProfile, Icons.person_rounded, '/profile'),
          ] else
            Padding(
              padding: const EdgeInsets.only(left: 8),
              child: FilledButton(
                style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12)),
                onPressed: () => context.go('/login'),
                child: Text(l.navLogin),
              ),
            ),
          SizedBox(width: narrow ? 8 : 24),
        ],
        bottom: const PreferredSize(
          preferredSize: Size.fromHeight(1),
          child: Divider(height: 1, color: Tokens.divider),
        ),
      ),
      body: scroll ? SingleChildScrollView(child: content) : content,
      bottomNavigationBar: bottom,
    );
  }
}
