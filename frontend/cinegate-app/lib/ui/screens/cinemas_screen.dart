import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../app_services.dart';
import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../session/city_choice.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/catalog_widgets.dart';
import '../widgets/city_bar.dart';
import '../widgets/now_builder.dart';
import '../widgets/pagination_bar.dart';
import '../widgets/poster.dart';

/// Cinemas of the chosen city with the address (spec 036, R5).
class CinemasScreen extends StatelessWidget {
  const CinemasScreen({super.key, this.page = 1});

  final int page;

  @override
  Widget build(BuildContext context) => CatalogBuilder(builder: (context, catalog) {
        final l = AppLocalizations.of(context);
        final chosen = context.watch<CityChoice>().city;
        final city = chosen != null && catalog.cities.contains(chosen) ? chosen : null;
        final cinemas = catalog.cinemasIn(city);
        final current = PageOf.of(cinemas, page);
        final now = context.read<AppServices>().now();
        return AppShell(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            CityBar(cities: catalog.cities),
            const SizedBox(height: 24),
            PageTitle(l.cinemasTitle),
            if (cinemas.isEmpty) Text(l.cinemasEmpty, style: const TextStyle(color: Tokens.textSecondary)),
            for (final cinema in current.items)
              Padding(
                padding: const EdgeInsets.only(bottom: 12),
                child: Card(
                  child: ListTile(
                    key: ValueKey('cinema-${cinema.id}'),
                    contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 10),
                    leading: const Icon(Icons.theaters_rounded, color: Tokens.accent),
                    title: Text(cinema.name, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 17)),
                    subtitle: Padding(
                      padding: const EdgeInsets.only(top: 4),
                      child: Text(
                        '${cinema.address?.full ?? l.cinemaNoAddress}\n'
                        '${l.cinemaShowtimes(catalog.onSaleOf(cinema.id, now).length)}',
                        style: const TextStyle(color: Tokens.textSecondary, height: 1.4),
                      ),
                    ),
                    trailing: const Icon(Icons.chevron_right_rounded),
                    onTap: () => context.go('/cinemas/${cinema.id}'),
                  ),
                ),
              ),
            PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
          ]),
        );
      });
}

/// Page of a cinema: address, "Como chegar" and the showtimes grouped by movie (spec 036, R5).
class CinemaScreen extends StatelessWidget {
  const CinemaScreen({super.key, required this.partnerId, this.page = 1});

  final String partnerId;
  final int page;

  /// External map with the address (opens in a new tab).
  static Uri directionsOf(CinemaAddress address) =>
      Uri.https('www.google.com', '/maps/search/', {'api': '1', 'query': address.full});

  @override
  Widget build(BuildContext context) => CatalogBuilder(builder: (context, catalog) {
        final l = AppLocalizations.of(context);
        final cinema = catalog.cinema(partnerId);
        if (cinema == null) {
          return AppShell(child: Text(l.cinemaNotFound, style: const TextStyle(color: Tokens.textSecondary)));
        }
        final address = cinema.address;
        return AppShell(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(cinema.name, style: Theme.of(context).textTheme.displaySmall),
            const SizedBox(height: 8),
            Text(address?.full ?? l.cinemaNoAddress, style: const TextStyle(color: Tokens.textSecondary, fontSize: 16)),
            if (address != null) ...[
              const SizedBox(height: 12),
              OutlinedButton.icon(
                key: const ValueKey('directions'),
                icon: const Icon(Icons.directions_rounded),
                label: Text(l.cinemaDirections),
                onPressed: () => launchUrl(directionsOf(address), webOnlyWindowName: '_blank'),
              ),
            ],
            const SizedBox(height: 28),
            NowBuilder(
              every: const Duration(seconds: 30),
              builder: (context, now) {
                /*only what can still be bought: a showtime closed for sale or over leaves the page (and its movie, when
                it was the last one), also while the page is open*/
                final movies = Catalog([cinema], {cinema.id: catalog.onSaleOf(cinema.id, now)}).movies(null, now);
                final current = PageOf.of(movies, page);
                return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  if (movies.isEmpty) Text(l.noShowtimes, style: const TextStyle(color: Tokens.textSecondary)),
                  for (final movie in current.items)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 28),
                      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                        InkWell(
                          onTap: () => context.go('/movies/${movie.slug}'),
                          child: Poster(title: movie.title, url: movie.posterUrl, width: 96),
                        ),
                        const SizedBox(width: 16),
                        Expanded(
                          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                            Text(movie.title, style: Theme.of(context).textTheme.titleLarge),
                            const SizedBox(height: 10),
                            PagedShowtimes(showtimes: [for (final s in movie.showtimes) s.showtime], now: now),
                          ]),
                        ),
                      ]),
                    ),
                  PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
                ]);
              },
            ),
          ]),
        );
      });
}
