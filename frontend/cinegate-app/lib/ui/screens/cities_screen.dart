import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../session/city_choice.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/catalog_widgets.dart';
import '../widgets/pagination_bar.dart';

/// Cities with a cinema (spec 036, R5): choosing one goes back to Em cartaz, filtered by it.
class CitiesScreen extends StatelessWidget {
  const CitiesScreen({super.key, this.page = 1});

  final int page;

  @override
  Widget build(BuildContext context) => CatalogBuilder(builder: (context, catalog) {
        final l = AppLocalizations.of(context);
        final choice = context.watch<CityChoice>();
        final cities = catalog.cities;
        final current = PageOf.of(cities, page);
        Future<void> choose(City? city) async {
          await choice.choose(city);
          if (context.mounted) context.go('/');
        }

        return AppShell(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            PageTitle(l.citiesTitle, subtitle: l.citiesSubtitle),
            if (cities.isEmpty)
              Text(l.citiesEmpty, style: const TextStyle(color: Tokens.textSecondary))
            else ...[
              _CityTile(
                key: const ValueKey('city-all'),
                label: l.cityAll,
                detail: l.cityCinemas(catalog.partners.length),
                selected: choice.city == null,
                onTap: () => choose(null),
              ),
              for (final city in current.items)
                _CityTile(
                  key: ValueKey('city-${city.key}'),
                  label: city.label,
                  detail: l.cityCinemas(catalog.cinemasIn(city).length),
                  selected: choice.city == city,
                  onTap: () => choose(city),
                ),
            ],
            PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
          ]),
        );
      });
}

class _CityTile extends StatelessWidget {
  const _CityTile({super.key, required this.label, required this.detail, required this.selected, required this.onTap});

  final String label;
  final String detail;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(bottom: 10),
        child: Card(
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(Tokens.radius),
            side: BorderSide(color: selected ? Tokens.accent : Colors.transparent),
          ),
          child: ListTile(
            contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 6),
            leading: Icon(selected ? Icons.place_rounded : Icons.location_city_rounded,
                color: selected ? Tokens.accent : Tokens.textSecondary),
            title: Text(label, style: const TextStyle(fontWeight: FontWeight.w600)),
            subtitle: Text(detail, style: const TextStyle(color: Tokens.textSecondary)),
            trailing: const Icon(Icons.chevron_right_rounded),
            onTap: onTap,
          ),
        ),
      );
}
