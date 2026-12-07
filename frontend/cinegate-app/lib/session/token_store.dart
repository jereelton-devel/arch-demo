import 'package:shared_preferences/shared_preferences.dart';

/// Where the customer tokens survive a page reload. Browser storage (localStorage): accepted for the demonstration,
/// HttpOnly cookies come with spec 013 (spec 014, risks).
abstract class TokenStore {
  Future<Map<String, String>> read();

  Future<void> write(Map<String, String> values);

  Future<void> clear();
}

class PreferencesTokenStore implements TokenStore {
  static const _prefix = 'cinegate.session.';

  @override
  Future<Map<String, String>> read() async {
    final prefs = await SharedPreferences.getInstance();
    return {
      for (final key in prefs.getKeys().where((k) => k.startsWith(_prefix)))
        key.substring(_prefix.length): prefs.getString(key) ?? '',
    };
  }

  @override
  Future<void> write(Map<String, String> values) async {
    final prefs = await SharedPreferences.getInstance();
    for (final entry in values.entries) {
      await prefs.setString(_prefix + entry.key, entry.value);
    }
  }

  @override
  Future<void> clear() async {
    final prefs = await SharedPreferences.getInstance();
    for (final key in prefs.getKeys().where((k) => k.startsWith(_prefix)).toList()) {
      await prefs.remove(key);
    }
  }
}

class MemoryTokenStore implements TokenStore {
  final Map<String, String> values = {};

  @override
  Future<Map<String, String>> read() async => Map.of(values);

  @override
  Future<void> write(Map<String, String> newValues) async => values.addAll(newValues);

  @override
  Future<void> clear() async => values.clear();
}
