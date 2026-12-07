import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../l10n_gen.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import 'app_footer.dart';
import 'logo.dart';

/// Item of the main menu (spec 036, R1).
class _MenuItem {
  const _MenuItem(this.label, this.icon, this.path);

  final String label;
  final IconData icon;
  final String path;

  /// Active on its page and on the pages under it (/cinemas/:id under Cinemas, /movies/:slug under Em cartaz).
  bool activeAt(String location) => path == '/'
      ? location == '/' || location.startsWith('/movies') || location.startsWith('/partners')
      : location == path || location.startsWith('$path/');
}

/// Page frame: top bar with the logo and the main menu (a side menu below 720 px), content centered up to the max
/// width, and the footer (at the bottom of the screen when the page is short).
class AppShell extends StatelessWidget {
  const AppShell({super.key, required this.child, this.scroll = true, this.bottom, this.header});

  final Widget child;
  final bool scroll;

  /// Fixed bar at the bottom (e.g. the reservation timer and the main action).
  final Widget? bottom;

  /// Full-width block above the content on a phone (the banner), inside the max width on larger screens.
  final Widget? header;

  static const double drawerBelow = 720;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final session = context.watch<Session>();
    final width = MediaQuery.sizeOf(context).width;
    final narrow = width < 640;
    final compact = width < drawerBelow;
    final location = GoRouterState.of(context).uri.path;
    final items = [
      _MenuItem(l.navShowtimes, Icons.local_movies_rounded, '/'),
      _MenuItem(l.navCinemas, Icons.theaters_rounded, '/cinemas'),
      _MenuItem(l.navCities, Icons.location_city_rounded, '/cities'),
      _MenuItem(l.navPrices, Icons.sell_rounded, '/prices'),
    ];
    final accountItems = [
      if (session.isLoggedIn) ...[
        _MenuItem(l.navOrders, Icons.confirmation_number_rounded, '/orders'),
        _MenuItem(l.navProfile, Icons.person_rounded, '/profile'),
      ],
    ];
    Widget topItem(_MenuItem item, {bool iconOnly = false}) {
      final active = item.activeAt(location);
      final color = active ? Tokens.accent : Tokens.textPrimary;
      return iconOnly
          ? IconButton(
              key: ValueKey('nav-${item.path}'),
              tooltip: item.label,
              icon: Icon(item.icon, color: color),
              onPressed: () => context.go(item.path))
          : TextButton.icon(
              key: ValueKey('nav-${item.path}'),
              icon: Icon(item.icon, size: 18),
              label: Text(item.label, style: TextStyle(fontWeight: active ? FontWeight.w700 : FontWeight.w500)),
              style: TextButton.styleFrom(foregroundColor: color),
              onPressed: () => context.go(item.path),
            );
    }

    final login = Padding(
      padding: const EdgeInsets.only(left: 8),
      child: FilledButton(
        style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12)),
        onPressed: () => context.go('/login'),
        child: Text(l.navLogin),
      ),
    );
    final padded = Padding(padding: EdgeInsets.symmetric(horizontal: narrow ? 16 : 24, vertical: 24), child: child);
    final content = Column(children: [
      if (header != null)
        narrow
            ? header!
            : Padding(
                padding: const EdgeInsets.fromLTRB(24, 24, 24, 0),
                child: ConstrainedBox(
                    constraints: const BoxConstraints(maxWidth: Tokens.maxContentWidth - 48), child: header),
              ),
      Center(
        child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: Tokens.maxContentWidth), child: padded),
      ),
    ]);
    return Scaffold(
      appBar: AppBar(
        toolbarHeight: 64,
        titleSpacing: compact ? 0 : 24,
        automaticallyImplyLeading: false,
        leading: compact
            ? Builder(
                builder: (context) => IconButton(
                  key: const ValueKey('menu'),
                  tooltip: l.menu,
                  icon: const Icon(Icons.menu_rounded),
                  onPressed: () => Scaffold.of(context).openDrawer(),
                ),
              )
            : null,
        title: InkWell(onTap: () => context.go('/'), child: const CineGateLogo(size: 30)),
        actions: [
          if (!compact) for (final item in items) topItem(item, iconOnly: width < 1000),
          if (!compact) const SizedBox(width: 8),
          for (final item in accountItems) topItem(item, iconOnly: true),
          if (!session.isLoggedIn) login,
          SizedBox(width: narrow ? 8 : 24),
        ],
        bottom: const PreferredSize(
          preferredSize: Size.fromHeight(1),
          child: Divider(height: 1, color: Tokens.divider),
        ),
      ),
      drawer: compact
          ? Drawer(
              backgroundColor: Tokens.surface,
              child: SafeArea(
                child: ListView(padding: const EdgeInsets.symmetric(vertical: 12), children: [
                  const Padding(
                      padding: EdgeInsets.fromLTRB(20, 8, 20, 16),
                      child: Align(alignment: Alignment.centerLeft, child: CineGateLogo(size: 30))),
                  for (final item in [...items, ...accountItems])
                    Builder(
                      builder: (context) => ListTile(
                        key: ValueKey('drawer-${item.path}'),
                        leading:
                            Icon(item.icon, color: item.activeAt(location) ? Tokens.accent : Tokens.textSecondary),
                        title: Text(item.label),
                        selected: item.activeAt(location),
                        selectedColor: Tokens.accent,
                        selectedTileColor: Tokens.surfaceHigh,
                        onTap: () {
                          Scaffold.of(context).closeDrawer();
                          context.go(item.path);
                        },
                      ),
                    ),
                ]),
              ),
            )
          : null,
      body: scroll
          ? LayoutBuilder(
              builder: (context, viewport) => SingleChildScrollView(
                child: ConstrainedBox(
                  constraints: BoxConstraints(minHeight: viewport.maxHeight),
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [content, const AppFooter()],
                  ),
                ),
              ),
            )
          : content,
      bottomNavigationBar: bottom,
    );
  }
}
