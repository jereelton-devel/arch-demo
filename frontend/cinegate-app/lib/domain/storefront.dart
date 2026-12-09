import '../models/catalog.dart';
import 'sales_window.dart';

/// Showcase of the app (spec 036): the cinemas and their showtimes, seen by movie, cinema and city.

/// "O Último Algoritmo" -> "o-ultimo-algoritmo": the same movie in several cinemas is one card (D2).
String slugOf(String text) {
  const from = 'áàâãäéèêëíìîïóòôõöúùûüçñ';
  const to = 'aaaaaeeeeiiiiooooouuuucn';
  final buffer = StringBuffer();
  for (final rune in text.toLowerCase().runes) {
    final char = String.fromCharCode(rune);
    final index = from.indexOf(char);
    buffer.write(index >= 0 ? to[index] : char);
  }
  return buffer.toString().replaceAll(RegExp(r'[^a-z0-9]+'), '-').replaceAll(RegExp(r'^-+|-+$'), '');
}

/// A city with cinemas. [key] ("SP|São Paulo") is what the app keeps as the chosen city.
class City {
  const City(this.name, this.state);

  final String name;
  final String state;

  String get key => '$state|$name';

  String get label => '$name – $state';

  static City? fromKey(String? key) {
    if (key == null || !key.contains('|')) return null;
    final parts = key.split('|');
    return City(parts.sublist(1).join('|'), parts.first);
  }

  bool has(Partner partner) {
    final address = partner.address;
    return address != null && address.state.toUpperCase() == state && slugOf(address.city) == slugOf(name);
  }

  @override
  bool operator ==(Object other) => other is City && other.key == key;

  @override
  int get hashCode => key.hashCode;
}

/// A showtime and the cinema that shows it.
class CinemaShowtime {
  const CinemaShowtime(this.partner, this.showtime);

  final Partner partner;
  final Showtime showtime;
}

/// A movie on display: its showtimes in every cinema of the chosen city.
class Movie {
  Movie(this.slug, this.title, this.showtimes);

  final String slug;
  final String title;

  /// Sorted by the start.
  final List<CinemaShowtime> showtimes;

  String? get posterUrl => _first((s) => s.posterUrl);

  String? get bannerUrl => _first((s) => s.bannerUrl);

  /// Movie sheet (R14): the fields sent by the cinemas joined, the first value of each field; null = none.
  MovieDetails? get details {
    MovieDetails? joined;
    for (final item in showtimes) {
      final sheet = item.showtime.movie;
      if (sheet == null) continue;
      joined = joined == null ? sheet : joined.completedBy(sheet);
    }
    return joined == null || joined.isEmpty ? null : joined;
  }

  /// Length of the movie: the longest showtime with an end told by the partner (it may include the trailers).
  Duration? get duration {
    Duration? longest;
    for (final item in showtimes) {
      final end = item.showtime.endsAt;
      if (end == null) continue;
      final length = end.difference(item.showtime.startsAt);
      if (longest == null || length > longest) longest = length;
    }
    return longest;
  }

  String? _first(String? Function(Showtime) of) {
    for (final item in showtimes) {
      final value = of(item.showtime);
      if (value != null && value.isNotEmpty) return value;
    }
    return null;
  }

  List<Partner> get cinemas {
    final seen = <String>{};
    return [
      for (final s in showtimes)
        if (seen.add(s.partner.id)) s.partner
    ];
  }

  /// First showtime still on sale (null when all are closed).
  CinemaShowtime? nextOnSale(DateTime now) {
    for (final s in showtimes) {
      if (saleStateOf(s.showtime, now) != SaleState.closed) return s;
    }
    return null;
  }

  double get lowestPrice => showtimes.map((s) => s.showtime.lowestPrice).reduce((a, b) => a < b ? a : b);
}

/// Lowest and highest price of a ticket type in the showtimes of a cinema.
class PriceRange {
  PriceRange(this.label, this.min, this.max);

  final String label;
  double min;
  double max;
}

/// Everything the showcase shows, loaded once per page.
class Catalog {
  Catalog(this.partners, this.showtimesByPartner);

  final List<Partner> partners;
  final Map<String, List<Showtime>> showtimesByPartner;

  /// Cities with a cinema, by name.
  List<City> get cities {
    final found = <City>{
      for (final p in partners)
        if (p.address != null) City(p.address!.city, p.address!.state.toUpperCase()),
    }.toList();
    found.sort((a, b) => slugOf(a.label).compareTo(slugOf(b.label)));
    return found;
  }

  /// Cinemas of the city (all of them when [city] is null).
  List<Partner> cinemasIn(City? city) => [
        for (final p in partners)
          if (city == null || city.has(p)) p
      ];

  Partner? cinema(String partnerId) {
    for (final p in partners) {
      if (p.id == partnerId) return p;
    }
    return null;
  }

  List<Showtime> showtimesOf(String partnerId) => showtimesByPartner[partnerId] ?? const [];

  /// Showtimes of the cinema that can still be bought (closed for sale or over are left out of the showcase).
  List<Showtime> onSaleOf(String partnerId, DateTime now) => onSale(showtimesOf(partnerId), now);

  /// Movies of the city with a showtime still on sale, grouped by the normalized title, the next one first. Only the
  /// showtimes on sale count: a movie whose showtimes are all closed is out of the showcase (2026-12-09).
  List<Movie> movies(City? city, DateTime now) {
    final bySlug = <String, List<CinemaShowtime>>{};
    final titles = <String, String>{};
    for (final partner in cinemasIn(city)) {
      for (final showtime in onSaleOf(partner.id, now)) {
        final slug = slugOf(showtime.movieTitle);
        titles.putIfAbsent(slug, () => showtime.movieTitle);
        bySlug.putIfAbsent(slug, () => []).add(CinemaShowtime(partner, showtime));
      }
    }
    final movies = [
      for (final entry in bySlug.entries)
        Movie(entry.key, titles[entry.key]!,
            entry.value..sort((a, b) => a.showtime.startsAt.compareTo(b.showtime.startsAt))),
    ];
    movies.sort((a, b) {
      final na = a.nextOnSale(now), nb = b.nextOnSale(now);
      if ((na == null) != (nb == null)) return na == null ? 1 : -1;
      final ta = (na ?? a.showtimes.first).showtime.startsAt, tb = (nb ?? b.showtimes.first).showtime.startsAt;
      final byTime = ta.compareTo(tb);
      return byTime != 0 ? byTime : a.slug.compareTo(b.slug);
    });
    return movies;
  }

  /// The movie in every cinema (the movie page lists all cities; the chosen one comes first).
  Movie? movie(String slug, DateTime now) {
    for (final m in movies(null, now)) {
      if (m.slug == slug) return m;
    }
    return null;
  }

  /// Banner highlights: movies of the city with a banner and a showtime on sale (at most [max]).
  List<Movie> highlights(City? city, DateTime now, {int max = 5}) =>
      movies(city, now).where((m) => m.bannerUrl != null && m.nextOnSale(now) != null).take(max).toList();

  /// Ticket types of a cinema with the price range of its showtimes still on sale, in the order the partner tells them.
  List<PriceRange> prices(String partnerId, DateTime now) {
    final ranges = <String, PriceRange>{};
    for (final showtime in onSaleOf(partnerId, now)) {
      for (final type in showtime.ticketTypes) {
        final range = ranges.putIfAbsent(type.code, () => PriceRange(type.label, type.price, type.price));
        if (type.price < range.min) range.min = type.price;
        if (type.price > range.max) range.max = type.price;
      }
    }
    return ranges.values.toList();
  }
}

/// Kind of a banner media, by the extension of the URL (spec 036, R7).
enum MediaKind { image, animation, video }

MediaKind mediaKindOf(String url) {
  final path = Uri.tryParse(url)?.path.toLowerCase() ?? url.toLowerCase();
  if (path.endsWith('.mp4') || path.endsWith('.webm')) return MediaKind.video;
  if (path.endsWith('.gif')) return MediaKind.animation;
  return MediaKind.image;
}

/// One page of a list (spec 036, R9): 20 items per page, pages counted from 1 in the URL.
class PageOf<T> {
  PageOf._(this.items, this.page, this.pages, this.total);

  static const int size = 20;

  final List<T> items;
  final int page;
  final int pages;
  final int total;

  bool get paginated => pages > 1;

  /// [page] outside the pages falls on the nearest one.
  factory PageOf.of(List<T> all, int page) {
    final pages = all.isEmpty ? 1 : (all.length + size - 1) ~/ size;
    final current = page.clamp(1, pages);
    final start = (current - 1) * size;
    return PageOf._(all.sublist(start, (start + size).clamp(0, all.length)), current, pages, all.length);
  }

  /// A page the server already cut ([total] items in all).
  factory PageOf.server(List<T> items, int page, int total) =>
      PageOf._(items, page, total == 0 ? 1 : (total + size - 1) ~/ size, total);
}

/// Page of the URL (?page=2); 1 when absent or invalid.
int pageOf(Uri uri) => int.tryParse(uri.queryParameters['page'] ?? '') ?? 1;

/// Numbers of the pagination bar: first, last and the neighbors of the current one; null = "…".
List<int?> pageNumbers(int page, int pages) {
  final shown = <int>{1, pages, page - 1, page, page + 1}.where((n) => n >= 1 && n <= pages).toList()..sort();
  final result = <int?>[];
  for (final n in shown) {
    if (result.isNotEmpty && n - result.last! > 1) result.add(null);
    result.add(n);
  }
  return result;
}
