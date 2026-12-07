import 'dart:async';

import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';

/// Rebuilds every second with the current time of the app clock (countdowns, "started X min ago").
class NowBuilder extends StatefulWidget {
  const NowBuilder({super.key, required this.builder, this.every = const Duration(seconds: 1)});

  final Widget Function(BuildContext context, DateTime now) builder;
  final Duration every;

  @override
  State<NowBuilder> createState() => _NowBuilderState();
}

class _NowBuilderState extends State<NowBuilder> {
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(widget.every, (_) {
      if (mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => widget.builder(context, context.read<AppServices>().now());
}
