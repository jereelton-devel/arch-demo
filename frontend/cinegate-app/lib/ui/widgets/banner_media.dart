import 'package:flutter/material.dart';
import 'package:video_player/video_player.dart';

import '../../domain/storefront.dart';

/// Media of a banner slide (spec 036, R7): image and animation (GIF) by Image.network, video muted in a loop by
/// video_player. An error falls on [fallback].
class BannerMedia extends StatelessWidget {
  const BannerMedia({super.key, required this.url, required this.fallback});

  final String url;
  final Widget fallback;

  @override
  Widget build(BuildContext context) => mediaKindOf(url) == MediaKind.video
      ? _BannerVideo(url: url, fallback: fallback)
      : Image.network(url, fit: BoxFit.cover, errorBuilder: (context, error, stack) => fallback);
}

class _BannerVideo extends StatefulWidget {
  const _BannerVideo({required this.url, required this.fallback});

  final String url;
  final Widget fallback;

  @override
  State<_BannerVideo> createState() => _BannerVideoState();
}

class _BannerVideoState extends State<_BannerVideo> {
  VideoPlayerController? _controller;
  bool _failed = false;

  @override
  void initState() {
    super.initState();
    final controller = VideoPlayerController.networkUrl(Uri.parse(widget.url));
    _controller = controller;
    _start(controller);
  }

  /// Muted (the browser only plays a muted video by itself), in a loop.
  Future<void> _start(VideoPlayerController controller) async {
    try {
      await controller.initialize();
      await controller.setVolume(0);
      await controller.setLooping(true);
      if (!mounted) return;
      setState(() {});
      await controller.play();
    } on Object {
      if (mounted) setState(() => _failed = true);
    }
  }

  @override
  void dispose() {
    _controller?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final controller = _controller;
    if (_failed || controller == null || !controller.value.isInitialized) return widget.fallback;
    return FittedBox(
      fit: BoxFit.cover,
      clipBehavior: Clip.hardEdge,
      child: SizedBox(
        width: controller.value.size.width,
        height: controller.value.size.height,
        child: VideoPlayer(controller),
      ),
    );
  }
}
