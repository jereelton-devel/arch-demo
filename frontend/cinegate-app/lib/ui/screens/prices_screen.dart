import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../session/city_choice.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/catalog_widgets.dart';
import '../widgets/city_bar.dart';
import '../widgets/pagination_bar.dart';

/// Prices (spec 036, R6): the ticket types of each cinema with the price range of the showtimes on display, and the
/// VIP block (benefits come with their own spec).
class PricesScreen extends StatelessWidget {
  const PricesScreen({super.key, this.page = 1});

  final int page;

  @override
  Widget build(BuildContext context) => CatalogBuilder(builder: (context, catalog) {
        final l = AppLocalizations.of(context);
        final chosen = context.watch<CityChoice>().city;
        final city = chosen != null && catalog.cities.contains(chosen) ? chosen : null;
        final current = PageOf.of(catalog.cinemasIn(city), page);
        final now = context.read<AppServices>().now();
        return AppShell(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            CityBar(cities: catalog.cities),
            const SizedBox(height: 24),
            PageTitle(l.pricesTitle, subtitle: l.pricesSubtitle),
            Container(
              key: const ValueKey('vip'),
              width: double.infinity,
              margin: const EdgeInsets.only(bottom: 24),
              padding: const EdgeInsets.all(20),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(Tokens.radius),
                gradient: LinearGradient(colors: [Tokens.accent.withOpacity(0.25), Tokens.secondary.withOpacity(0.25)]),
                border: Border.all(color: Tokens.accent.withOpacity(0.6)),
              ),
              child: Row(children: [
                const Icon(Icons.workspace_premium_rounded, color: Tokens.accent, size: 32),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(l.vipTitle, style: Theme.of(context).textTheme.titleLarge),
                    const SizedBox(height: 4),
                    Text(l.vipSoon, style: const TextStyle(color: Tokens.textSecondary)),
                  ]),
                ),
              ]),
            ),
            for (final cinema in current.items)
              Padding(
                padding: const EdgeInsets.only(bottom: 16),
                child: Card(
                  key: ValueKey('prices-${cinema.id}'),
                  child: Padding(
                    padding: const EdgeInsets.all(20),
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text(cinema.name, style: Theme.of(context).textTheme.titleLarge),
                      if (cinema.address != null)
                        Text(placeOf(cinema), style: const TextStyle(color: Tokens.textSecondary)),
                      const SizedBox(height: 12),
                      if (catalog.prices(cinema.id, now).isEmpty)
                        Text(l.pricesEmpty, style: const TextStyle(color: Tokens.textSecondary)),
                      for (final range in catalog.prices(cinema.id, now))
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 6),
                          child: Row(children: [
                            Expanded(child: Text(range.label)),
                            Text(
                              range.min == range.max
                                  ? formatMoney(range.min)
                                  : l.priceRange(formatMoney(range.min), formatMoney(range.max)),
                              style: const TextStyle(color: Tokens.accent, fontWeight: FontWeight.w600),
                            ),
                          ]),
                        ),
                    ]),
                  ),
                ),
              ),
            PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
          ]),
        );
      });
}
