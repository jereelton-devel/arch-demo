import '../models/catalog.dart';

/// Room drawn from the seat codes (row letter + number: A1, A2, B1...), as the partner tells only code/status/kind.
/// A rectangular grid until the room layout of spec 009; a missing number in a row leaves a gap.
class SeatGrid {
  SeatGrid._(this.rows, this.columns, this._byRow);

  final List<String> rows;
  final int columns;
  final Map<String, Map<int, Seat>> _byRow;

  static final _code = RegExp(r'^([A-Za-z]+)(\d+)$');

  factory SeatGrid.of(List<Seat> seats) {
    final byRow = <String, Map<int, Seat>>{};
    var columns = 0;
    for (final seat in seats) {
      final match = _code.firstMatch(seat.code);
      if (match == null) continue;
      final row = match.group(1)!.toUpperCase();
      final number = int.parse(match.group(2)!);
      byRow.putIfAbsent(row, () => {})[number] = seat;
      if (number > columns) columns = number;
    }
    final rows = byRow.keys.toList()
      ..sort((a, b) => a.length != b.length ? a.length.compareTo(b.length) : a.compareTo(b));
    return SeatGrid._(rows, columns, byRow);
  }

  /// Seat at the row and number (1-based), or null for a gap.
  Seat? at(String row, int number) => _byRow[row]?[number];

  bool get isEmpty => rows.isEmpty;
}

/// At most 10 seats per order (ORDER contract).
const maxSeatsPerOrder = 10;

/// Order of the seats: row (A, B... AA) then number (A2 before A10).
int compareSeatCodes(String a, String b) {
  final ma = SeatGrid._code.firstMatch(a);
  final mb = SeatGrid._code.firstMatch(b);
  if (ma == null || mb == null) return a.compareTo(b);
  final ra = ma.group(1)!.toUpperCase();
  final rb = mb.group(1)!.toUpperCase();
  if (ra != rb) return ra.length != rb.length ? ra.length.compareTo(rb.length) : ra.compareTo(rb);
  return int.parse(ma.group(2)!).compareTo(int.parse(mb.group(2)!));
}
