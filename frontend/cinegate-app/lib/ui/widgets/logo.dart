import 'package:flutter/material.dart';

import '../../theme/tokens.dart';

/// Logo of the platform: the name in the marquee font with the curtain -> neon gradient, printed on a film strip
/// (two frames, perforations on the top and bottom edges). [size] is the height of the letters.
class CineGateLogo extends StatelessWidget {
  const CineGateLogo({super.key, this.size = 30});

  final double size;

  static const gradient = LinearGradient(colors: [Tokens.primary, Tokens.secondary]);

  @override
  Widget build(BuildContext context) {
    final band = size * 0.32;
    return Semantics(
      label: 'CineGate',
      excludeSemantics: true,
      child: CustomPaint(
        painter: FilmStripPainter(band: band),
        child: Padding(
          padding: EdgeInsets.fromLTRB(size * 0.26, band + size * 0.1, size * 0.26, band + size * 0.04),
          child: ShaderMask(
            shaderCallback: (bounds) => gradient.createShader(bounds),
            child: Text('CINEGATE',
                style: TextStyle(
                    fontFamily: Tokens.display,
                    fontSize: size,
                    letterSpacing: size * 0.04,
                    color: Colors.white,
                    height: 1)),
          ),
        ),
      ),
    );
  }
}

/// Film strip behind the logo: two black frames side by side, each with a row of white perforations in the [band]
/// on the top and on the bottom edge.
class FilmStripPainter extends CustomPainter {
  const FilmStripPainter({required this.band});

  final double band;

  @override
  void paint(Canvas canvas, Size size) {
    final film = Paint()..color = Colors.black;
    final hole = Paint()..color = Colors.white;
    final gap = band * 0.12;
    final frameWidth = (size.width - gap) / 2;
    final holeSide = band * 0.6;
    final pitch = holeSide * 1.9;
    for (var f = 0; f < 2; f++) {
      final left = f * (frameWidth + gap);
      final frame = Rect.fromLTWH(left, 0, frameWidth, size.height);
      canvas.drawRRect(RRect.fromRectAndRadius(frame, Radius.circular(band * 0.4)), film);
      final count = ((frameWidth - holeSide) / pitch).floor() + 1;
      final start = left + (frameWidth - ((count - 1) * pitch + holeSide)) / 2;
      for (var i = 0; i < count; i++) {
        final x = start + i * pitch;
        for (final y in [(band - holeSide) / 2, size.height - band + (band - holeSide) / 2]) {
          canvas.drawRRect(
              RRect.fromRectAndRadius(Rect.fromLTWH(x, y, holeSide, holeSide), Radius.circular(holeSide * 0.18)), hole);
        }
      }
    }
  }

  @override
  bool shouldRepaint(FilmStripPainter oldDelegate) => oldDelegate.band != band;
}
