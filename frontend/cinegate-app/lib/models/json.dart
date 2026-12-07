/// Helpers to read the backend JSON: dates are UTC LocalDateTime without zone ("2026-12-08T19:00:00").
DateTime? utc(Object? value) {
  if (value == null) return null;
  final text = value as String;
  final hasZone = text.endsWith('Z') || RegExp(r'[+-]\d\d:\d\d$').hasMatch(text);
  return DateTime.parse(hasZone ? text : '${text}Z');
}

double money(Object? value) => value == null ? 0 : (value as num).toDouble();

List<T> listOf<T>(Object? value, T Function(Map<String, dynamic>) parse) =>
    value == null ? <T>[] : (value as List).map((e) => parse(e as Map<String, dynamic>)).toList();
