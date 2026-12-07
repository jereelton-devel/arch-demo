import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../session/city_choice.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/banner_carousel.dart';
import '../widgets/catalog_widgets.dart';
import '../widgets/city_bar.dart';
import '../widgets/pagination_bar.dart';

/// Em cartaz (spec 036, R3): the banner of highlights and the movies of the chosen city, one card per movie.
class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key, this.page = 1});

  final int page;

  @override
  Widget build(BuildContext context) => CatalogBuilder(builder: (context, catalog) => _Storefront(catalog, page));
}

class _Storefront extends StatelessWidget {
  const _Storefront(this.catalog, this.page);

  final Catalog catalog;
  final int page;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final now = context.read<AppServices>().now();
    final chosen = context.watch<CityChoice>().city;
    final city = chosen != null && catalog.cities.contains(chosen) ? chosen : null;
    final movies = catalog.movies(city, now);
    final current = PageOf.of(movies, page);
    return AppShell(
      header: BannerCarousel(key: ValueKey(city?.key ?? 'all'), movies: catalog.highlights(city, now)),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        CityBar(cities: catalog.cities),
        const SizedBox(height: 24),
        PageTitle(l.homeTitle, subtitle: l.homeSubtitle),
        if (catalog.partners.isEmpty)
          Text(l.noPartners, style: const TextStyle(color: Tokens.textSecondary))
        else if (movies.isEmpty)
          Text(l.moviesEmpty, style: const TextStyle(color: Tokens.textSecondary))
        else
          responsiveGrid(
            itemWidth: 200,
            min: 2,
            children: (width) => [for (final m in current.items) MovieCard(movie: m, now: now, width: width)],
          ),
        PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
      ]),
    );
  }
}
