import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../domain/storefront.dart';

/// City chosen by the customer (spec 036, R2), kept in the browser storage. Null = all cities.
class CityChoice extends ChangeNotifier {
  static const _key = 'cinegate.city';
  static const _askedKey = 'cinegate.city.asked';

  City? _city;
  bool _asked = false;

  City? get city => _city;

  /// The first visit already invited the customer to choose (the invitation shows once).
  bool get asked => _asked;

  Future<void> restore() async {
    final prefs = await SharedPreferences.getInstance();
    _city = City.fromKey(prefs.getString(_key));
    _asked = prefs.getBool(_askedKey) ?? false;
    notifyListeners();
  }

  Future<void> choose(City? city) async {
    _city = city;
    _asked = true;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    if (city == null) {
      await prefs.remove(_key);
    } else {
      await prefs.setString(_key, city.key);
    }
    await prefs.setBool(_askedKey, true);
  }

  Future<void> dismissInvitation() async {
    _asked = true;
    notifyListeners();
    await (await SharedPreferences.getInstance()).setBool(_askedKey, true);
  }
}
