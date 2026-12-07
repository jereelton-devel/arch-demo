import 'package:flutter/material.dart';

import '../../theme/tokens.dart';

/// Provisional logo: the name in the marquee font with the curtain -> neon gradient.
class CineGateLogo extends StatelessWidget {
  const CineGateLogo({super.key, this.size = 30});

  final double size;

  @override
  Widget build(BuildContext context) => ShaderMask(
        shaderCallback: (bounds) => Tokens.highlight.createShader(bounds),
        child: Text('CINEGATE',
            style: TextStyle(
                fontFamily: Tokens.display, fontSize: size, letterSpacing: 2.5, color: Colors.white, height: 1)),
      );
}
