import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../api/cinegate_api.dart';
import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../domain/sales_window.dart';
import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../theme/tokens.dart';
import 'async_view.dart';
import 'poster.dart';
import 'status_chip.dart';

/// Loads the showcase once and builds the page with it (retry on error).
class CatalogBuilder extends StatefulWidget {
  const CatalogBuilder({super.key, required this.builder});

  final Widget Function(BuildContext context, Catalog catalog) builder;

  @override
  State<CatalogBuilder> createState() => _CatalogBuilderState();
}

class _CatalogBuilderState extends State<CatalogBuilder> {
  late Future<Catalog> _future = loadCatalog(context.read<AppServices>().api);

  @override
  Widget build(BuildContext context) => AsyncView<Catalog>(
        future: _future,
        onRetry: () => setState(() => _future = loadCatalog(context.read<AppServices>().api)),
        builder: widget.builder,
      );
}

/// Goes to [page] of the current list (?page=, spec 036 R9); page 1 leaves the URL clean.
void goToPage(BuildContext context, int page) {
  final uri = GoRouterState.of(context).uri;
  final query = Map<String, String>.from(uri.queryParameters);
  if (page <= 1) {
    query.remove('page');
  } else {
    query['page'] = '$page';
  }
  /*a new Uri, not uri.replace: replace(queryParameters: null) keeps the old query, so page 1 never came back*/
  context.go(Uri(path: uri.path, queryParameters: query.isEmpty ? null : query).toString());
}

/// Columns of ~[itemWidth] px that fit, filling the width (one or two on a phone).
Widget responsiveGrid(
    {required double itemWidth, required List<Widget> Function(double width) children, int min = 1, int max = 6}) {
  return LayoutBuilder(builder: (context, constraints) {
    const gap = 16.0;
    final columns = ((constraints.maxWidth + gap) / (itemWidth + gap)).floor().clamp(min, max);
    final width = (constraints.maxWidth - gap * (columns - 1)) / columns;
    return Wrap(spacing: gap, runSpacing: gap, children: children(width));
  });
}

/// Card of a movie: poster, title, cinemas, next showtime and the lowest price.
class MovieCard extends StatelessWidget {
  const MovieCard({super.key, required this.movie, required this.now, required this.width});

  final Movie movie;
  final DateTime now;
  final double width;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final next = movie.nextOnSale(now);
    return SizedBox(
      width: width,
      /*one button for screen readers: poster, title, cinemas, next time and price read together*/
      child: MergeSemantics(
        child: Semantics(
          button: true,
          child: Opacity(
            opacity: next == null ? 0.6 : 1,
            child: InkWell(
              key: ValueKey('movie-${movie.slug}'),
              borderRadius: BorderRadius.circular(Tokens.radius),
              onTap: () => context.go('/movies/${movie.slug}'),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Poster(title: movie.title, url: movie.posterUrl),
                const SizedBox(height: 10),
                Text(movie.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
                const SizedBox(height: 4),
                Text(l.movieCinemas(movie.cinemas.length),
                    style: const TextStyle(color: Tokens.textSecondary, fontSize: 13)),
                const SizedBox(height: 2),
                Text(next == null ? l.movieNoSale : l.movieNext(formatDateTime(next.showtime.startsAt)),
                    style: const TextStyle(color: Tokens.textSecondary, fontSize: 13)),
                const SizedBox(height: 6),
                Text(l.fromPrice(formatMoney(movie.lowestPrice)),
                    style: const TextStyle(color: Tokens.accent, fontWeight: FontWeight.w600)),
              ]),
            ),
          ),
        ),
      ),
    );
  }
}

/// A showtime to choose (time, date, room, price and the badges of the sale window, spec 033), with the "Comprar"
/// button right below the price; the card and the button open the seats.
class ShowtimeTile extends StatelessWidget {
  const ShowtimeTile({super.key, required this.showtime, required this.now, this.width = 180});

  final Showtime showtime;
  final DateTime now;
  final double width;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final state = saleStateOf(showtime, now);
    final closed = state == SaleState.closed;
    void open() => context.go('/partners/${showtime.partnerId}/showtimes/${showtime.id}');
    return SizedBox(
      width: width,
      child: MergeSemantics(
        child: Semantics(
          button: !closed,
          child: Opacity(
            opacity: closed ? 0.55 : 1,
            child: Card(
              clipBehavior: Clip.antiAlias,
              child: InkWell(
                key: ValueKey('showtime-${showtime.id}'),
                onTap: closed ? null : open,
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(formatTime(showtime.startsAt), style: Theme.of(context).textTheme.headlineSmall),
                    const SizedBox(height: 2),
                    Text('${formatDateTime(showtime.startsAt)} · ${showtime.room}',
                        style: const TextStyle(color: Tokens.textSecondary, fontSize: 12)),
                    if (state == SaleState.lateSale) ...[
                      const SizedBox(height: 6),
                      InfoBadge(
                          label: l.badgeStarted(minutesSinceStart(showtime, now)),
                          color: Tokens.warning,
                          icon: Icons.schedule_rounded),
                    ],
                    if (closed) ...[
                      const SizedBox(height: 6),
                      InfoBadge(label: l.badgeClosed, color: Tokens.textSecondary, icon: Icons.block_rounded),
                    ],
                    const SizedBox(height: 8),
                    Text(l.fromPrice(formatMoney(showtime.lowestPrice)),
                        style: const TextStyle(color: Tokens.accent, fontWeight: FontWeight.w600, fontSize: 13)),
                    if (!closed) ...[
                      const SizedBox(height: 12),
                      SizedBox(
                        width: double.infinity,
                        child: FilledButton.icon(
                          key: ValueKey('buy-${showtime.id}'),
                          icon: const Icon(Icons.confirmation_number_rounded, size: 18),
                          label: Text(l.showtimeBuy),
                          onPressed: open,
                        ),
                      ),
                    ],
                  ]),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Showtimes of one cinema (or one movie) with their own pagination (20 per page).
class PagedShowtimes extends StatefulWidget {
  const PagedShowtimes({super.key, required this.showtimes, required this.now});

  final List<Showtime> showtimes;
  final DateTime now;

  @override
  State<PagedShowtimes> createState() => _PagedShowtimesState();
}

class _PagedShowtimesState extends State<PagedShowtimes> {
  int _page = 1;

  @override
  Widget build(BuildContext context) {
    final page = PageOf.of(widget.showtimes, _page);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      responsiveGrid(
        itemWidth: 170,
        min: 2,
        children: (width) => [for (final s in page.items) ShowtimeTile(showtime: s, now: widget.now, width: width)],
      ),
      _LocalPagination(page: page.page, pages: page.pages, onPage: (n) => setState(() => _page = n)),
    ]);
  }
}

class _LocalPagination extends StatelessWidget {
  const _LocalPagination({required this.page, required this.pages, required this.onPage});

  final int page;
  final int pages;
  final ValueChanged<int> onPage;

  @override
  Widget build(BuildContext context) {
    if (pages <= 1) return const SizedBox.shrink();
    final l = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.only(top: 8),
      child: Row(children: [
        IconButton(
            tooltip: l.pagePrevious,
            onPressed: page > 1 ? () => onPage(page - 1) : null,
            icon: const Icon(Icons.chevron_left_rounded)),
        Text(l.pageOf(page, pages), style: const TextStyle(color: Tokens.textSecondary)),
        IconButton(
            tooltip: l.pageNext,
            onPressed: page < pages ? () => onPage(page + 1) : null,
            icon: const Icon(Icons.chevron_right_rounded)),
      ]),
    );
  }
}

/// "Bela Vista, São Paulo – SP" (or nothing without an address).
String placeOf(Partner partner) {
  final a = partner.address;
  return a == null ? '' : '${a.district}, ${a.city} – ${a.state}';
}

/// Section title of the pages.
class PageTitle extends StatelessWidget {
  const PageTitle(this.title, {super.key, this.subtitle});

  final String title;
  final String? subtitle;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(bottom: 16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(title, style: Theme.of(context).textTheme.headlineMedium),
          if (subtitle != null) ...[
            const SizedBox(height: 6),
            Text(subtitle!, style: const TextStyle(color: Tokens.textSecondary)),
          ],
        ]),
      );
}
