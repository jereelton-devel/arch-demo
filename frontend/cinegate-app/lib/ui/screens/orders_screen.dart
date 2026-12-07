import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../domain/storefront.dart';
import '../../l10n_gen.dart';
import '../../models/order.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/catalog_widgets.dart';
import '../widgets/pagination_bar.dart';
import '../widgets/status_chip.dart';

/// Orders of the logged customer, newest first.
class OrdersScreen extends StatefulWidget {
  const OrdersScreen({super.key, this.page = 1});

  /// Page of the list, cut by the platform (spec 036, R9 and R12).
  final int page;

  @override
  State<OrdersScreen> createState() => _OrdersScreenState();
}

class _OrdersScreenState extends State<OrdersScreen> {
  late Future<PageOf<Order>> _future = _load();

  Future<PageOf<Order>> _load() => context.read<AppServices>().api.ordersPage(widget.page);

  @override
  void didUpdateWidget(OrdersScreen old) {
    super.didUpdateWidget(old);
    if (old.page != widget.page) _future = _load();
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(l.ordersTitle, style: Theme.of(context).textTheme.headlineMedium),
        const SizedBox(height: 20),
        AsyncView<PageOf<Order>>(
          future: _future,
          onRetry: () => setState(() => _future = _load()),
          builder: (context, current) => current.items.isEmpty && current.page == 1
              ? Text(l.noOrders, style: const TextStyle(color: Tokens.textSecondary))
              : Column(children: [
                  for (final order in current.items)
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
                  PaginationBar(page: current.page, pages: current.pages, onPage: (n) => goToPage(context, n)),
                ]),
        ),
      ]),
    );
  }
}
