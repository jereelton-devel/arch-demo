import 'package:flutter/material.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'api/api_client.dart';
import 'api/cinegate_api.dart';
import 'app.dart';
import 'app_services.dart';
import 'config/app_config.dart';
import 'router.dart';
import 'session/session.dart';
import 'session/token_store.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  /*clean URLs (/account/verify?token=...), as in the link of the verification e-mail*/
  usePathUrlStrategy();
  await initializeDateFormatting('pt_BR');
  final config = AppConfig.fromEnvironment();
  final session = Session(config: config, store: PreferencesTokenStore());
  await session.restore();
  final services = AppServices(api: HttpCineGateApi(ApiClient(config: config, session: session)), session: session);
  await services.city.restore();
  runApp(CineGateApp(services: services, router: buildRouter(session)));
}
