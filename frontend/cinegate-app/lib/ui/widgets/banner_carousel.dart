import 'dart:async';

import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../theme/tokens.dart';
import 'banner_media.dart';
import 'logo.dart';

/// Landscape banner (16:9) of the showcase (spec 036, R7): the highlights in a carousel that changes every 6 s and
/// pauses under the mouse or the finger. Without highlights, the platform banner keeps the space.
class BannerCarousel extends StatefulWidget {
  const BannerCarousel({super.key, required this.movies, this.interval = const Duration(seconds: 6)});

  final List<Movie> movies;
  final Duration interval;

  @override
  State<BannerCarousel> createState() => _BannerCarouselState();
}

class _BannerCarouselState extends State<BannerCarousel> {
  int _index = 0;
  bool _paused = false;
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    if (widget.movies.length > 1) {
      _timer = Timer.periodic(widget.interval, (_) {
        if (!_paused && mounted) setState(() => _index = (_index + 1) % widget.movies.length);
      });
    }
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final narrow = MediaQuery.sizeOf(context).width < 640;
    final movies = widget.movies;
    final Widget content;
    if (movies.isEmpty) {
      content = const DefaultBanner();
    } else {
      final movie = movies[_index.clamp(0, movies.length - 1)];
      content = Stack(fit: StackFit.expand, children: [
        AnimatedSwitcher(
          duration: const Duration(milliseconds: 500),
          child: SizedBox.expand(
            key: ValueKey(movie.slug),
            child: BannerMedia(url: movie.bannerUrl!, fallback: const DefaultBanner(showText: false)),
          ),
        ),
        const DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.bottomCenter,
              end: Alignment.topCenter,
              colors: [Color(0xE60F0D15), Color(0x000F0D15)],
              stops: [0, 0.6],
            ),
          ),
        ),
        Positioned(
          left: narrow ? 16 : 32,
          right: narrow ? 16 : 32,
          bottom: narrow ? 16 : 28,
          child: Row(crossAxisAlignment: CrossAxisAlignment.end, children: [
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
                Text(movie.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(fontFamily: Tokens.display, fontSize: narrow ? 20 : 28, height: 1)),
                const SizedBox(height: 4),
                Text(movie.cinemas.map((c) => c.name).join(' · '),
                    maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(color: Tokens.textSecondary)),
              ]),
            ),
            const SizedBox(width: 12),
            FilledButton(
              key: ValueKey('banner-${movie.slug}'),
              onPressed: () => context.go('/movies/${movie.slug}'),
              child: Text(l.bannerSeeShowtimes),
            ),
          ]),
        ),
        if (movies.length > 1)
          Positioned(
            top: 12,
            right: 16,
            child: Row(children: [
              for (var i = 0; i < movies.length; i++)
                Semantics(
                  button: true,
                  label: l.bannerSlide(i + 1, movies.length),
                  child: GestureDetector(
                    onTap: () => setState(() => _index = i),
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 250),
                      margin: const EdgeInsets.only(left: 6),
                      width: i == _index ? 22 : 8,
                      height: 8,
                      decoration: BoxDecoration(
                        color: i == _index ? Tokens.accent : Colors.white54,
                        borderRadius: BorderRadius.circular(4),
                      ),
                    ),
                  ),
                ),
            ]),
          ),
      ]);
    }
    return MouseRegion(
      onEnter: (_) => _paused = true,
      onExit: (_) => _paused = false,
      child: Listener(
        onPointerDown: (_) => _paused = true,
        onPointerUp: (_) => _paused = false,
        onPointerCancel: (_) => _paused = false,
        child: ClipRRect(
          borderRadius: BorderRadius.circular(narrow ? 0 : Tokens.radius * 1.5),
          child: AspectRatio(aspectRatio: 16 / 9, child: content),
        ),
      ),
    );
  }
}

/// Banner of the platform: the identity gradient with the logo (no highlight, or the media failed).
class DefaultBanner extends StatelessWidget {
  const DefaultBanner({super.key, this.showText = true});

  final bool showText;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return DecoratedBox(
      key: const ValueKey('default-banner'),
      decoration: const BoxDecoration(
        gradient: RadialGradient(
          center: Alignment(0.6, -0.4),
          radius: 1.3,
          colors: [Tokens.surfaceHigh, Tokens.background],
        ),
      ),
      child: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: FittedBox(
            fit: BoxFit.scaleDown,
            child: Column(mainAxisSize: MainAxisSize.min, children: [
              const CineGateLogo(size: 64),
              if (showText) ...[
                const SizedBox(height: 12),
                Text(l.bannerDefaultTitle, style: Theme.of(context).textTheme.headlineMedium),
                const SizedBox(height: 6),
                Text(l.bannerDefaultSubtitle, style: const TextStyle(color: Tokens.textPrimary)),
              ],
            ]),
          ),
        ),
      ),
    );
  }
}
