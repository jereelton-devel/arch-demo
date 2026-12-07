import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../domain/sales_window.dart';
import '../../l10n_gen.dart';
import '../../models/catalog.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/now_builder.dart';
import '../widgets/status_chip.dart';

/// Cinemas (partners) and their showtimes.
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  late Future<List<_PartnerShowtimes>> _future = _load();

  Future<List<_PartnerShowtimes>> _load() async {
    final api = context.read<AppServices>().api;
    final partners = await api.partners();
    return Future.wait(partners.map((p) async {
      final showtimes = await api.showtimes(p.id);
      showtimes.sort((a, b) => a.startsAt.compareTo(b.startsAt));
      return _PartnerShowtimes(p, showtimes);
    }));
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        _Hero(title: l.homeTitle, subtitle: l.homeSubtitle),
        const SizedBox(height: 32),
        AsyncView<List<_PartnerShowtimes>>(
          future: _future,
          onRetry: () => setState(() => _future = _load()),
          builder: (context, data) {
            if (data.isEmpty) return Text(l.noPartners);
            return Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [for (final item in data) _PartnerSection(item: item)],
            );
          },
        ),
      ]),
    );
  }
}

class _PartnerShowtimes {
  _PartnerShowtimes(this.partner, this.showtimes);

  final Partner partner;
  final List<Showtime> showtimes;
}

class _Hero extends StatelessWidget {
  const _Hero({required this.title, required this.subtitle});

  final String title;
  final String subtitle;

  @override
  Widget build(BuildContext context) => Container(
        width: double.infinity,
        padding: const EdgeInsets.all(28),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(Tokens.radius * 1.5),
          gradient: LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: [Tokens.primary.withOpacity(0.85), Tokens.secondary.withOpacity(0.75)],
          ),
        ),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(title, style: Theme.of(context).textTheme.displaySmall),
          const SizedBox(height: 8),
          Text(subtitle, style: const TextStyle(fontSize: 16)),
        ]),
      );
}

class _PartnerSection extends StatelessWidget {
  const _PartnerSection({required this.item});

  final _PartnerShowtimes item;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.only(bottom: 36),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          const Icon(Icons.theaters_rounded, color: Tokens.accent),
          const SizedBox(width: 10),
          Text(item.partner.name, style: Theme.of(context).textTheme.headlineSmall),
        ]),
        const SizedBox(height: 14),
        if (item.showtimes.isEmpty)
          Text(l.noShowtimes, style: const TextStyle(color: Tokens.textSecondary))
        else
          NowBuilder(
            every: const Duration(seconds: 30),
            builder: (context, now) => LayoutBuilder(builder: (context, constraints) {
              /*as many columns of ~300 px as fit, the cards filling the width (one column on a phone)*/
              const gap = 16.0;
              final columns = ((constraints.maxWidth + gap) / (300 + gap)).floor().clamp(1, 4);
              final width = (constraints.maxWidth - gap * (columns - 1)) / columns;
              return Wrap(
                spacing: gap,
                runSpacing: gap,
                children: [for (final s in item.showtimes) ShowtimeCard(showtime: s, now: now, width: width)],
              );
            }),
          ),
      ]),
    );
  }
}

class ShowtimeCard extends StatelessWidget {
  const ShowtimeCard({super.key, required this.showtime, required this.now, this.width = 330});

  final Showtime showtime;
  final DateTime now;
  final double width;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final state = saleStateOf(showtime, now);
    final closed = state == SaleState.closed;
    return SizedBox(
      width: width,
      child: Opacity(
        opacity: closed ? 0.55 : 1,
        child: Card(
          clipBehavior: Clip.antiAlias,
          child: InkWell(
            key: ValueKey('showtime-${showtime.id}'),
            onTap: closed ? null : () => context.go('/partners/${showtime.partnerId}/showtimes/${showtime.id}'),
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(formatTime(showtime.startsAt), style: Theme.of(context).textTheme.headlineMedium),
                if (state != SaleState.open) ...[
                  const SizedBox(height: 6),
                  if (state == SaleState.lateSale)
                    InfoBadge(
                        label: l.badgeStarted(minutesSinceStart(showtime, now)),
                        color: Tokens.warning,
                        icon: Icons.schedule_rounded),
                  if (closed) InfoBadge(label: l.badgeClosed, color: Tokens.textSecondary, icon: Icons.block_rounded),
                ],
                const SizedBox(height: 4),
                Text(showtime.movieTitle,
                    style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w600), maxLines: 2, overflow: TextOverflow.ellipsis),
                const SizedBox(height: 6),
                Text('${formatDateTime(showtime.startsAt)} · ${showtime.room}',
                    style: const TextStyle(color: Tokens.textSecondary, fontSize: 13)),
                const SizedBox(height: 12),
                Text(l.fromPrice(formatMoney(showtime.lowestPrice)),
                    style: const TextStyle(color: Tokens.accent, fontWeight: FontWeight.w600)),
              ]),
            ),
          ),
        ),
      ),
    );
  }
}
