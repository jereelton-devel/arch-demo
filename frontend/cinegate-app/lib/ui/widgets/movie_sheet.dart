import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';
import 'package:video_player/video_player.dart';

import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../theme/tokens.dart';

/// Brazilian age rating (ClassInd) with its official colors: L green, 10 blue, 12 yellow, 14 orange, 16 red, 18 black.
class AgeRatingBadge extends StatelessWidget {
  const AgeRatingBadge({super.key, required this.rating, this.size = 34});

  final String rating;
  final double size;

  static const _colors = {
    'L': Color(0xFF0C9447),
    '10': Color(0xFF0F7DC2),
    '12': Color(0xFFF8C411),
    '14': Color(0xFFE67824),
    '16': Color(0xFFDB2827),
    '18': Color(0xFF1D1815),
  };

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final color = _colors[rating] ?? Tokens.surfaceHigh;
    final label = rating == 'L' ? l.ageRatingFree : l.ageRatingMin(rating);
    return Tooltip(
      message: label,
      child: Semantics(
        label: label,
        excludeSemantics: true,
        child: Container(
          key: ValueKey('age-rating-$rating'),
          width: size,
          height: size,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(6),
            border: rating == '18' ? Border.all(color: Colors.white70) : null,
          ),
          child: Text(rating,
              style: TextStyle(
                  fontFamily: Tokens.display,
                  fontSize: size * 0.62,
                  height: 1,
                  color: rating == '12' ? Colors.black : Colors.white)),
        ),
      ),
    );
  }
}

/// "2h 05min" (or "95 min" below an hour).
String durationLabel(AppLocalizations l, Duration duration) {
  final minutes = duration.inMinutes;
  if (minutes < 60) return l.durationMinutes(minutes);
  return l.durationHoursMinutes(minutes ~/ 60, (minutes % 60).toString().padLeft(2, '0'));
}

/// Line under the title: age rating, genres, length, year and country (only what the partner sent).
class MovieFacts extends StatelessWidget {
  const MovieFacts({super.key, required this.movie});

  final Movie movie;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final details = movie.details;
    final duration = movie.duration;
    final facts = [
      if (details != null && details.genres.isNotEmpty) details.genres.join(', '),
      if (duration != null) durationLabel(l, duration),
      if (details?.releaseYear != null) '${details!.releaseYear}',
      if (details?.country != null) details!.country!,
    ];
    final rating = details?.ageRating;
    if (rating == null && facts.isEmpty) return const SizedBox.shrink();
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Wrap(spacing: 12, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        if (rating != null) AgeRatingBadge(rating: rating),
        if (facts.isNotEmpty)
          Text(facts.join('  ·  '), style: const TextStyle(color: Tokens.textPrimary, fontSize: 15)),
      ]),
      if (details != null && details.contentDescriptors.isNotEmpty)
        Padding(
          padding: const EdgeInsets.only(top: 6),
          child: Text(details.contentDescriptors.join(', '),
              style: const TextStyle(color: Tokens.textSecondary, fontSize: 13)),
        ),
    ]);
  }
}

/// Synopsis, credits and distributor of the movie (only what the partner sent; nothing when there is no sheet).
class MovieAbout extends StatelessWidget {
  const MovieAbout({super.key, required this.details});

  final MovieDetails details;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final credits = [
      if (details.director != null) (l.movieDirector, details.director!),
      if (details.cast.isNotEmpty) (l.movieCast, details.cast.join(', ')),
      if (details.distributor != null) (l.movieDistributor, details.distributor!),
    ];
    if (details.synopsis == null && credits.isEmpty) return const SizedBox.shrink();
    return ConstrainedBox(
      constraints: const BoxConstraints(maxWidth: 760),
      child: Column(key: const ValueKey('movie-about'), crossAxisAlignment: CrossAxisAlignment.start, children: [
        if (details.synopsis != null) ...[
          Text(l.movieSynopsis, style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 8),
          ExpandableText(text: details.synopsis!),
          const SizedBox(height: 16),
        ],
        for (final (label, value) in credits)
          Padding(
            padding: const EdgeInsets.only(bottom: 6),
            child: Text.rich(TextSpan(children: [
              TextSpan(text: '$label: ', style: const TextStyle(fontWeight: FontWeight.w600)),
              TextSpan(text: value, style: const TextStyle(color: Tokens.textSecondary)),
            ])),
          ),
      ]),
    );
  }
}

/// Text cut at [lines] lines with "Ler mais" / "Ler menos" when it is longer.
class ExpandableText extends StatefulWidget {
  const ExpandableText({super.key, required this.text, this.lines = 4});

  final String text;
  final int lines;

  @override
  State<ExpandableText> createState() => _ExpandableTextState();
}

class _ExpandableTextState extends State<ExpandableText> {
  bool _open = false;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    const style = TextStyle(color: Tokens.textPrimary, height: 1.5, fontSize: 15);
    return LayoutBuilder(builder: (context, constraints) {
      final painter = TextPainter(
        text: TextSpan(text: widget.text, style: style),
        maxLines: widget.lines,
        textDirection: Directionality.of(context),
      )..layout(maxWidth: constraints.maxWidth);
      final long = painter.didExceedMaxLines;
      return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(widget.text,
            key: const ValueKey('movie-synopsis'),
            style: style,
            maxLines: _open || !long ? null : widget.lines,
            overflow: _open || !long ? null : TextOverflow.ellipsis),
        if (long)
          TextButton(
            key: const ValueKey('movie-synopsis-toggle'),
            style: TextButton.styleFrom(padding: EdgeInsets.zero, minimumSize: const Size(0, 36)),
            onPressed: () => setState(() => _open = !_open),
            child: Text(_open ? l.movieReadLess : l.movieReadMore),
          ),
      ]);
    });
  }
}

/// "Trailer": an MP4/WebM video plays in a dialog with controls; another address (a video page) opens outside.
class TrailerButton extends StatelessWidget {
  const TrailerButton({super.key, required this.title, required this.url});

  final String title;
  final String url;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return OutlinedButton.icon(
      key: const ValueKey('movie-trailer'),
      icon: const Icon(Icons.play_circle_outline_rounded),
      label: Text(l.movieTrailer),
      onPressed: () => mediaKindOf(url) == MediaKind.video
          ? showDialog<void>(context: context, builder: (context) => TrailerDialog(title: title, url: url))
          : launchUrl(Uri.parse(url), webOnlyWindowName: '_blank'),
    );
  }
}

class TrailerDialog extends StatefulWidget {
  const TrailerDialog({super.key, required this.title, required this.url});

  final String title;
  final String url;

  @override
  State<TrailerDialog> createState() => _TrailerDialogState();
}

class _TrailerDialogState extends State<TrailerDialog> {
  late final VideoPlayerController _controller = VideoPlayerController.networkUrl(Uri.parse(widget.url));
  bool _ready = false;
  bool _failed = false;

  @override
  void initState() {
    super.initState();
    _start();
  }

  /// Opened by a click, so the browser lets it play with sound.
  Future<void> _start() async {
    try {
      await _controller.initialize();
      if (!mounted) return;
      setState(() => _ready = true);
      await _controller.play();
    } catch (_) {
      if (mounted) setState(() => _failed = true);
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Dialog(
      backgroundColor: Colors.black,
      insetPadding: const EdgeInsets.all(16),
      clipBehavior: Clip.antiAlias,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 960),
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 4, 8),
            child: Row(children: [
              Expanded(
                  child: Text(l.movieTrailerOf(widget.title),
                      style: Theme.of(context).textTheme.titleMedium, overflow: TextOverflow.ellipsis)),
              IconButton(
                  tooltip: l.close,
                  icon: const Icon(Icons.close_rounded),
                  onPressed: () => Navigator.of(context).pop()),
            ]),
          ),
          AspectRatio(
            aspectRatio: _ready ? _controller.value.aspectRatio : 16 / 9,
            child: _failed
                ? Center(child: Text(l.movieTrailerUnavailable, style: const TextStyle(color: Tokens.textSecondary)))
                : _ready
                    ? VideoPlayer(_controller)
                    : const Center(child: CircularProgressIndicator()),
          ),
          if (_ready)
            ValueListenableBuilder<VideoPlayerValue>(
              valueListenable: _controller,
              builder: (context, value, _) => Row(children: [
                IconButton(
                  key: const ValueKey('trailer-play'),
                  tooltip: value.isPlaying ? l.videoPause : l.videoPlay,
                  icon: Icon(value.isPlaying ? Icons.pause_rounded : Icons.play_arrow_rounded),
                  onPressed: () => value.isPlaying ? _controller.pause() : _controller.play(),
                ),
                Expanded(
                  child: VideoProgressIndicator(_controller,
                      allowScrubbing: true,
                      colors: const VideoProgressColors(playedColor: Tokens.primary, bufferedColor: Tokens.divider)),
                ),
                IconButton(
                  tooltip: value.volume == 0 ? l.videoUnmute : l.videoMute,
                  icon: Icon(value.volume == 0 ? Icons.volume_off_rounded : Icons.volume_up_rounded),
                  onPressed: () => _controller.setVolume(value.volume == 0 ? 1 : 0),
                ),
              ]),
            ),
        ]),
      ),
    );
  }
}
