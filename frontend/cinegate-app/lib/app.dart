import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import 'app_services.dart';
import 'l10n_gen.dart';
import 'theme/app_theme.dart';

/// Root of the customer app: services, theme, pt-BR texts and the routes.
class CineGateApp extends StatelessWidget {
  const CineGateApp({super.key, required this.services, required this.router});

  final AppServices services;
  final GoRouter router;

  @override
  Widget build(BuildContext context) => MultiProvider(
        providers: [
          Provider<AppServices>.value(value: services),
          ChangeNotifierProvider.value(value: services.session),
          ChangeNotifierProvider.value(value: services.city),
        ],
        child: MaterialApp.router(
          title: 'CineGate',
          debugShowCheckedModeBanner: false,
          theme: buildTheme(),
          routerConfig: router,
          locale: const Locale('pt', 'BR'),
          supportedLocales: const [Locale('pt', 'BR'), Locale('pt')],
          localizationsDelegates: const [
            AppLocalizations.delegate,
            GlobalMaterialLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
            GlobalCupertinoLocalizations.delegate,
          ],
        ),
      );
}
