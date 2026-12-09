import '../l10n_gen.dart';

/// Validators of the account forms (same rules as the platform: e-mail and password of the sign-up, spec 015).
String? requiredField(AppLocalizations l, String? value) => (value ?? '').trim().isEmpty ? l.fieldRequired : null;

String? emailField(AppLocalizations l, String? value) =>
    requiredField(l, value) ?? (RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(value!.trim()) ? null : l.invalidEmail);

String? newPasswordField(AppLocalizations l, String? value) {
  final v = value ?? '';
  if (v.isEmpty) return l.fieldRequired;
  return v.length >= 8 && v.length <= 72 && RegExp(r'[A-Za-z]').hasMatch(v) && RegExp(r'\d').hasMatch(v)
      ? null
      : l.invalidPassword;
}
