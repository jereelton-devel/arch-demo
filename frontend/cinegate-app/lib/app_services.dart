import 'api/cinegate_api.dart';
import 'session/city_choice.dart';
import 'session/session.dart';

/// What the screens need from outside: the platform API, the session and the clock (fixed in the tests).
class AppServices {
  AppServices({required this.api, required this.session, CityChoice? city, DateTime Function()? clock})
      : city = city ?? CityChoice(),
        now = clock ?? DateTime.now;

  final CineGateApi api;
  final Session session;

  /// City of the showcase (spec 036).
  final CityChoice city;
  final DateTime Function() now;
}
