/// CPF helpers for the sign-up form (the backend validates it again).
String digitsOnly(String value) => value.replaceAll(RegExp(r'\D'), '');

bool isValidCpf(String value) {
  final cpf = digitsOnly(value);
  if (cpf.length != 11 || RegExp(r'^(\d)\1{10}$').hasMatch(cpf)) return false;
  final digits = cpf.split('').map(int.parse).toList();
  int check(int length) {
    var sum = 0;
    for (var i = 0; i < length; i++) {
      sum += digits[i] * (length + 1 - i);
    }
    final rest = (sum * 10) % 11;
    return rest == 10 ? 0 : rest;
  }

  return check(9) == digits[9] && check(10) == digits[10];
}

/// 52998224725 -> 529.982.247-25 (as typed).
String formatCpf(String value) {
  final d = digitsOnly(value);
  final b = StringBuffer();
  for (var i = 0; i < d.length && i < 11; i++) {
    if (i == 3 || i == 6) b.write('.');
    if (i == 9) b.write('-');
    b.write(d[i]);
  }
  return b.toString();
}
