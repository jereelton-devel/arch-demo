import 'api/cinegate_api.dart';
import 'session/session.dart';

/// What the screens need from outside: the platform API, the session and the clock (fixed in the tests).
class AppServices {
  AppServices({required this.api, required this.session, DateTime Function()? clock}) : now = clock ?? DateTime.now;

  final CineGateApi api;
  final Session session;
  final DateTime Function() now;
}
