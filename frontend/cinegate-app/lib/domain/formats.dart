import 'package:intl/intl.dart';

/// Formats of the customer content (pt-BR until the language choice, spec 027). Times in the browser time zone.
final _money = NumberFormat.currency(locale: 'pt_BR', symbol: r'R$');
final _dateTime = DateFormat("EEE, dd/MM 'às' HH:mm", 'pt_BR');
final _time = DateFormat('HH:mm', 'pt_BR');
final _date = DateFormat('dd/MM/yyyy', 'pt_BR');

String formatMoney(double value) => _money.format(value);

String formatDateTime(DateTime value) => _dateTime.format(value.toLocal());

String formatTime(DateTime value) => _time.format(value.toLocal());

String formatDate(DateTime value) => _date.format(value.toLocal());

/// 09:05 style countdown.
String formatCountdown(Duration value) {
  final total = value.isNegative ? 0 : value.inSeconds;
  final minutes = (total ~/ 60).toString().padLeft(2, '0');
  final seconds = (total % 60).toString().padLeft(2, '0');
  return '$minutes:$seconds';
}

/// dd/mm/yyyy typed in the forms; null when it is not a real date.
DateTime? parseBrDate(String text) {
  final m = RegExp(r'^(\d{2})/(\d{2})/(\d{4})$').firstMatch(text.trim());
  if (m == null) return null;
  final date = DateTime.tryParse('${m.group(3)}-${m.group(2)}-${m.group(1)}');
  return date != null && date.day == int.parse(m.group(1)!) ? date : null;
}
