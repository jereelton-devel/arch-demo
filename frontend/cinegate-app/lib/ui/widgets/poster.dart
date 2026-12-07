import 'package:flutter/material.dart';

import '../../l10n_gen.dart';
import '../../theme/tokens.dart';

/// Portrait poster (2:3) of a movie (spec 036, R8). Without a URL or when it fails to load: the initial of the movie
/// on the identity gradient, never the broken image icon.
class Poster extends StatelessWidget {
  const Poster({super.key, required this.title, this.url, this.width});

  final String title;
  final String? url;
  final double? width;

  @override
  Widget build(BuildContext context) {
    final placeholder = PosterPlaceholder(title: title);
    final image = url == null || url!.isEmpty
        ? placeholder
        : Image.network(
            url!,
            fit: BoxFit.cover,
            frameBuilder: (context, child, frame, sync) => sync
                ? child
                : AnimatedOpacity(
                    opacity: frame == null ? 0 : 1,
                    duration: const Duration(milliseconds: 300),
                    child: frame == null ? placeholder : child,
                  ),
            errorBuilder: (context, error, stack) => placeholder,
          );
    return Semantics(
      image: true,
      label: AppLocalizations.of(context).posterOf(title),
      excludeSemantics: true,
      child: SizedBox(
        width: width,
        child: AspectRatio(
          aspectRatio: 2 / 3,
          child: ClipRRect(borderRadius: BorderRadius.circular(Tokens.radius), child: image),
        ),
      ),
    );
  }
}

class PosterPlaceholder extends StatelessWidget {
  const PosterPlaceholder({super.key, required this.title});

  final String title;

  @override
  Widget build(BuildContext context) => DecoratedBox(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: [Tokens.primary.withOpacity(0.8), Tokens.secondary.withOpacity(0.8)],
          ),
        ),
        child: Center(
          child: Text(
            title.trim().isEmpty ? '?' : title.trim().characters.first.toUpperCase(),
            style: const TextStyle(fontFamily: Tokens.display, fontSize: 64, color: Colors.white),
          ),
        ),
      );
}
