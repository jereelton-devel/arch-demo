import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../l10n_gen.dart';
import '../../models/order.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/status_chip.dart';

/// Orders of the logged customer, newest first.
class OrdersScreen extends StatefulWidget {
  const OrdersScreen({super.key});

  @override
  State<OrdersScreen> createState() => _OrdersScreenState();
}

class _OrdersScreenState extends State<OrdersScreen> {
  late Future<List<Order>> _future = _load();

  Future<List<Order>> _load() async =>
      (await context.read<AppServices>().api.orders()).reversed.toList();

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(l.ordersTitle, style: Theme.of(context).textTheme.headlineMedium),
        const SizedBox(height: 20),
        AsyncView<List<Order>>(
          future: _future,
          onRetry: () => setState(() => _future = _load()),
          builder: (context, orders) => orders.isEmpty
              ? Text(l.noOrders, style: const TextStyle(color: Tokens.textSecondary))
              : Column(children: [
                  for (final order in orders)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: Card(
                        child: ListTile(
                          key: ValueKey('order-${order.id}'),
                          contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
                          leading: const Icon(Icons.confirmation_number_rounded, color: Tokens.accent),
                          title: Text(order.movieTitle, style: const TextStyle(fontWeight: FontWeight.w600)),
                          subtitle: Text(
                            '${formatDateTime(order.startsAt)} · ${l.orderSeats(order.seats.join(', '))}'
                            '${order.total == null ? '' : ' · ${formatMoney(order.total!)}'}',
                            style: const TextStyle(color: Tokens.textSecondary),
                          ),
                          trailing: StatusChip(order: order),
                          onTap: () => context.go('/orders/${order.id}'),
                        ),
                      ),
                    ),
                ]),
        ),
      ]),
    );
  }
}
