import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../session/city_choice.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/banner_media.dart';
import '../widgets/catalog_widgets.dart';
import '../widgets/movie_sheet.dart';
import '../widgets/now_builder.dart';
import '../widgets/pagination_bar.dart';
import '../widgets/poster.dart';

/// Page of a movie (spec 036, R4): the movie sheet sent by the partner (R14: rating, genres, length, synopsis,
/// credits, trailer), then where it shows, cinema by cinema, and the times. Choosing the time chooses the cinema. The
/// cinemas of the chosen city come first.
class MovieScreen extends StatelessWidget {
  const MovieScreen({super.key, required this.slug, this.page = 1});

  final String slug;
  final int page;

  @override
  Widget build(BuildContext context) => CatalogBuilder(builder: (context, catalog) {
        final l = AppLocalizations.of(context);
        final movie = catalog.movie(slug, context.read<AppServices>().now());
        if (movie == null) {
          return AppShell(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(l.movieNotFound, style: const TextStyle(color: Tokens.textSecondary)),
              const SizedBox(height: 16),
              FilledButton(onPressed: () => context.go('/'), child: Text(l.navShowtimes)),
            ]),
          );
        }
        return _MovieView(movie: movie, page: page);
      });
}

class _MovieView extends StatefulWidget {
  const _MovieView({required this.movie, required this.page});

  final Movie movie;
  final int page;

  @override
  State<_MovieView> createState() => _MovieViewState();
}

class _MovieViewState extends State<_MovieView> {
  /*"Escolha o cinema e o horário": where "Comprar ingressos" leads*/
  final _showtimesKey = GlobalKey();

  void _goToShowtimes() {
    final target = _showtimesKey.currentContext;
    if (target != null) {
      Scrollable.ensureVisible(target, duration: const Duration(milliseconds: 450), curve: Curves.easeInOut);
    }
  }

  @override
  Widget build(BuildContext context) {
    final movie = widget.movie;
    final page = widget.page;
    final l = AppLocalizations.of(context);
    final onSale = movie.nextOnSale(context.read<AppServices>().now()) != null;
    final buy = BuyButton(onSale: onSale, onPressed: _goToShowtimes);
    final narrow = MediaQuery.sizeOf(context).width < 640;
    final city = context.watch<CityChoice>().city;
    final cinemas = movie.cinemas;
    final here = [for (final c in cinemas) if (city == null || city.has(c)) c];
    final elsewhere = [for (final c in cinemas) if (!here.contains(c)) c];
    final ordered = [...here, ...elsewhere];
    final current = PageOf.of(ordered, page);
    final banner = movie.bannerUrl;
    final details = movie.details;
    final original = details?.originalTitle;
    final header = Row(crossAxisAlignment: CrossAxisAlignment.end, children: [
      Poster(title: movie.title, url: movie.posterUrl, width: narrow ? 110 : 160),
      const SizedBox(width: 20),
      Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(movie.title, style: Theme.of(context).textTheme.displaySmall),
          if (original != null && slugOf(original) != movie.slug)
            Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Text(l.movieOriginalTitle(original),
                  style: const TextStyle(color: Tokens.textSecondary, fontStyle: FontStyle.italic)),
            ),
          const SizedBox(height: 10),
          MovieFacts(movie: movie),
          const SizedBox(height: 8),
          Text(l.movieCinemas(cinemas.length), style: const TextStyle(color: Tokens.textSecondary)),
          const SizedBox(height: 14),
          Wrap(spacing: 12, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: [
            if (!narrow) buy,
            if (details?.trailerUrl != null) TrailerButton(title: movie.title, url: details!.trailerUrl!),
          ]),
        ]),
      ),
    ]);
    return AppShell(
      /*on a phone the purchase stays at hand while the synopsis is read*/
      bottom: narrow ? _BuyBar(price: movie.lowestPrice, onSale: onSale, button: buy) : null,
      header: banner == null
          ? null
          : ClipRRect(
              borderRadius: BorderRadius.circular(narrow ? 0 : Tokens.radius * 1.5),
              child: AspectRatio(
                aspectRatio: 21 / 9,
                child: BannerMedia(url: banner, fallback: const ColoredBox(color: Tokens.surface)),
              ),
            ),
      child: NowBuilder(
        every: const Duration(seconds: 30),
        builder: (context, now) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          header,
          if (details != null) ...[
            const SizedBox(height: 24),
            MovieAbout(details: details),
          ],
          const SizedBox(height: 28),
          Text(l.movieChooseCinema, key: _showtimesKey, style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 16),
          for (final cinema in current.items) ...[
            if (elsewhere.isNotEmpty && here.isNotEmpty && cinema == elsewhere.first)
              Padding(
                padding: const EdgeInsets.only(bottom: 16),
                child: Text(l.movieOtherCities, style: const TextStyle(color: Tokens.textSecondary, fontSize: 16)),
              ),
            _CinemaShowtimes(
              cinema: cinema,
              showtimes: [for (final s in movie.showtimes) if (s.partner.id == cinema.id) s.showtime],
              now: now,
            ),
          ],
          PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
        ]),
      ),
    );
  }
}

class _CinemaShowtimes extends StatelessWidget {
  const _CinemaShowtimes({required this.cinema, required this.showtimes, required this.now});

  final Partner cinema;
  final List<Showtime> showtimes;
  final DateTime now;

  @override
  Widget build(BuildContext context) => Padding(
        key: ValueKey('cinema-${cinema.id}'),
        padding: const EdgeInsets.only(bottom: 28),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          InkWell(
            onTap: () => context.go('/cinemas/${cinema.id}'),
            child: Row(children: [
              const Icon(Icons.theaters_rounded, color: Tokens.accent),
              const SizedBox(width: 10),
              Flexible(child: Text(cinema.name, style: Theme.of(context).textTheme.headlineSmall)),
            ]),
          ),
          if (cinema.address != null)
            Padding(
              padding: const EdgeInsets.only(left: 34, top: 2),
              child: Text(placeOf(cinema), style: const TextStyle(color: Tokens.textSecondary)),
            ),
          const SizedBox(height: 12),
          PagedShowtimes(showtimes: showtimes, now: now),
        ]),
      );
}

/// "Comprar ingressos": takes to the choice of the cinema and the time; "Vendas encerradas" when no showtime is on sale.
class BuyButton extends StatelessWidget {
  const BuyButton({super.key, required this.onSale, required this.onPressed});

  final bool onSale;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return FilledButton.icon(
      key: const ValueKey('movie-buy'),
      style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(horizontal: 22, vertical: 16)),
      icon: const Icon(Icons.confirmation_number_rounded),
      label: Text(onSale ? l.movieBuy : l.movieSalesClosed),
      onPressed: onSale ? onPressed : null,
    );
  }
}

class _BuyBar extends StatelessWidget {
  const _BuyBar({required this.price, required this.onSale, required this.button});

  final double price;
  final bool onSale;
  final Widget button;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Container(
      key: const ValueKey('movie-buy-bar'),
      color: Tokens.surface,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      child: SafeArea(
        child: Row(children: [
          if (onSale)
            Expanded(
              child: Text(l.fromPrice(formatMoney(price)),
                  style: const TextStyle(color: Tokens.accent, fontWeight: FontWeight.w600)),
            )
          else
            const Spacer(),
          button,
        ]),
      ),
    );
  }
}
