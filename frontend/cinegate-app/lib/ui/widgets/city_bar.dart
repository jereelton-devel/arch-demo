import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../session/city_choice.dart';
import '../../theme/tokens.dart';

/// "Você está em: <Cidade – UF>" with the cities that have a cinema (spec 036, R2), and the invitation to choose on
/// the first visit when there is more than one city.
class CityBar extends StatelessWidget {
  const CityBar({super.key, required this.cities});

  final List<City> cities;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final choice = context.watch<CityChoice>();
    final current = choice.city != null && cities.contains(choice.city) ? choice.city : null;
    final selector = Wrap(crossAxisAlignment: WrapCrossAlignment.center, spacing: 10, runSpacing: 6, children: [
      const Icon(Icons.place_rounded, color: Tokens.accent, size: 20),
      Text(l.cityLabel, style: const TextStyle(color: Tokens.textSecondary)),
      PopupMenuButton<String>(
        key: const ValueKey('city-selector'),
        tooltip: l.cityChange,
        initialValue: current?.key ?? '',
        onSelected: (key) => choice.choose(City.fromKey(key)),
        itemBuilder: (context) => [
          PopupMenuItem(value: '', child: Text(l.cityAll)),
          for (final city in cities) PopupMenuItem(value: city.key, child: Text(city.label)),
        ],
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
          decoration: BoxDecoration(
            color: Tokens.surfaceHigh,
            borderRadius: BorderRadius.circular(Tokens.radius),
            border: Border.all(color: Tokens.divider),
          ),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            Text(current?.label ?? l.cityAll, style: const TextStyle(fontWeight: FontWeight.w600)),
            const SizedBox(width: 6),
            const Icon(Icons.expand_more_rounded, size: 20),
          ]),
        ),
      ),
    ]);
    if (choice.asked || cities.length < 2) return selector;
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      selector,
      const SizedBox(height: 12),
      Container(
        key: const ValueKey('city-invite'),
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: Tokens.secondary.withOpacity(0.15),
          borderRadius: BorderRadius.circular(Tokens.radius),
          border: Border.all(color: Tokens.secondary.withOpacity(0.5)),
        ),
        child: Wrap(crossAxisAlignment: WrapCrossAlignment.center, spacing: 12, runSpacing: 8, children: [
          Text(l.cityInvite),
          FilledButton.tonal(onPressed: () => context.go('/cities'), child: Text(l.cityInviteChoose)),
          TextButton(onPressed: choice.dismissInvitation, child: Text(l.cityInviteLater)),
        ]),
      ),
    ]);
  }
}
