import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/cpf.dart';
import '../../domain/formats.dart';
import '../../l10n_gen.dart';
import '../../models/account.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/form_card.dart';
import '../widgets/terms_view.dart';

/// Sign-up of the customer (spec 015): personal data, postal code (completed by the backend) and the current terms.
class SignUpScreen extends StatefulWidget {
  const SignUpScreen({super.key});

  @override
  State<SignUpScreen> createState() => _SignUpScreenState();
}

class _SignUpScreenState extends State<SignUpScreen> {
  final _form = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _email = TextEditingController();
  final _password = TextEditingController();
  final _cpf = TextEditingController();
  final _phone = TextEditingController();
  final _birth = TextEditingController();
  final _postalCode = TextEditingController();
  final _number = TextEditingController();
  final _complement = TextEditingController();
  late Future<Terms> _terms = context.read<AppServices>().api.terms();
  bool _accepted = false;
  bool _tried = false;
  bool _busy = false;
  PostalAddress? _address;
  bool _addressMissing = false;
  String _lookedUp = '';

  @override
  void dispose() {
    for (final c in [_name, _email, _password, _cpf, _phone, _birth, _postalCode, _number, _complement]) {
      c.dispose();
    }
    super.dispose();
  }

  /// Shows the address of the postal code as soon as it has 8 digits (the USERS service completes it on its own).
  Future<void> _lookUp(String text) async {
    final digits = digitsOnly(text);
    if (digits == _lookedUp) return;
    _lookedUp = digits;
    setState(() {
      _address = null;
      _addressMissing = false;
    });
    if (digits.length != 8) return;
    try {
      final address = await context.read<AppServices>().api.address(digits);
      if (mounted && _lookedUp == digits) setState(() => _address = address);
    } catch (_) {
      if (mounted && _lookedUp == digits) setState(() => _addressMissing = true);
    }
  }

  Future<void> _submit(Terms terms) async {
    setState(() => _tried = true);
    if (!_form.currentState!.validate() || !_accepted) return;
    setState(() => _busy = true);
    try {
      await context.read<AppServices>().api.signUp(SignUpData(
            name: _name.text.trim(),
            email: _email.text.trim(),
            password: _password.text,
            document: digitsOnly(_cpf.text),
            phone: digitsOnly(_phone.text),
            birthDate: _birth.text.trim().isEmpty ? null : parseBrDate(_birth.text),
            postalCode: digitsOnly(_postalCode.text),
            number: _number.text.trim(),
            complement: _complement.text.trim(),
            acceptedTermsVersion: terms.version,
          ));
      if (mounted) context.go('/account/check-email?email=${Uri.encodeComponent(_email.text.trim())}');
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    String? required(String? v) => (v ?? '').trim().isEmpty ? l.fieldRequired : null;
    Widget field(String key, TextEditingController c, String label,
            {String? Function(String?)? validator,
            bool obscure = false,
            String? helper,
            TextInputType? type,
            List<TextInputFormatter>? formatters,
            ValueChanged<String>? onChanged}) =>
        Padding(
          padding: const EdgeInsets.only(bottom: 14),
          child: TextFormField(
            key: ValueKey('signup-$key'),
            controller: c,
            obscureText: obscure,
            keyboardType: type,
            inputFormatters: formatters,
            decoration: InputDecoration(labelText: label, helperText: helper),
            validator: validator,
            onChanged: onChanged,
          ),
        );
    return AppShell(
      child: FormCard(
        title: l.signUpTitle,
        subtitle: l.signUpSubtitle,
        maxWidth: 560,
        child: AsyncView<Terms>(
          future: _terms,
          onRetry: () => setState(() => _terms = context.read<AppServices>().api.terms()),
          builder: (context, terms) => Form(
            key: _form,
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              field('name', _name, l.nameLabel, validator: required),
              field('email', _email, l.emailLabel,
                  type: TextInputType.emailAddress,
                  validator: (v) =>
                      required(v) ??
                      (RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(v!.trim()) ? null : l.invalidEmail)),
              field('password', _password, l.passwordLabel,
                  obscure: true,
                  helper: l.passwordHint,
                  validator: (v) => v != null &&
                          v.length >= 8 &&
                          v.length <= 72 &&
                          RegExp(r'[A-Za-z]').hasMatch(v) &&
                          RegExp(r'\d').hasMatch(v)
                      ? null
                      : l.invalidPassword),
              field('cpf', _cpf, l.cpfLabel,
                  type: TextInputType.number,
                  formatters: [_CpfFormatter()],
                  validator: (v) => required(v) ?? (isValidCpf(v!) ? null : l.invalidCpf)),
              field('phone', _phone, l.phoneLabel,
                  type: TextInputType.phone,
                  validator: (v) => (v ?? '').trim().isEmpty || RegExp(r'^\d{10,15}$').hasMatch(digitsOnly(v!))
                      ? null
                      : l.invalidPhone),
              field('birth', _birth, l.birthLabel, type: TextInputType.datetime, validator: (v) {
                if ((v ?? '').trim().isEmpty) return null;
                final date = parseBrDate(v!);
                return date == null || !date.isBefore(DateTime.now()) ? l.invalidDate : null;
              }),
              Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Expanded(
                  flex: 2,
                  child: field('postal-code', _postalCode, l.postalCodeLabel,
                      type: TextInputType.number,
                      onChanged: _lookUp,
                      validator: (v) =>
                          required(v) ?? (RegExp(r'^\d{8}$').hasMatch(digitsOnly(v!)) ? null : l.invalidPostalCode)),
                ),
                const SizedBox(width: 12),
                Expanded(child: field('number', _number, l.numberLabel, validator: required)),
              ]),
              if (_address != null || _addressMissing)
                Padding(
                  padding: const EdgeInsets.only(bottom: 14),
                  child: Row(children: [
                    Icon(_address != null ? Icons.place_rounded : Icons.help_outline_rounded,
                        size: 18, color: _address != null ? Tokens.accent : Tokens.warning),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(_address?.toString() ?? l.postalCodeNotFound,
                          key: const ValueKey('signup-address'),
                          style: TextStyle(color: _address != null ? Tokens.textPrimary : Tokens.warning)),
                    ),
                  ]),
                ),
              field('complement', _complement, l.complementLabel),
              const SizedBox(height: 4),
              CheckboxListTile(
                key: const ValueKey('signup-terms'),
                value: _accepted,
                contentPadding: EdgeInsets.zero,
                controlAffinity: ListTileControlAffinity.leading,
                activeColor: Tokens.primary,
                title: Text(l.termsAccept),
                subtitle:
                    _tried && !_accepted ? Text(l.termsRequired, style: const TextStyle(color: Tokens.error)) : null,
                onChanged: (v) => setState(() => _accepted = v ?? false),
              ),
              Align(
                alignment: Alignment.centerLeft,
                child: TextButton.icon(
                  icon: const Icon(Icons.description_outlined),
                  label: Text('${l.termsRead} (${terms.version})'),
                  onPressed: () => showTermsDialog(context, terms),
                ),
              ),
              const SizedBox(height: 16),
              FilledButton(
                key: const ValueKey('signup-submit'),
                onPressed: _busy ? null : () => _submit(terms),
                child: Text(l.signUpButton),
              ),
            ]),
          ),
        ),
      ),
    );
  }
}

class _CpfFormatter extends TextInputFormatter {
  @override
  TextEditingValue formatEditUpdate(TextEditingValue oldValue, TextEditingValue newValue) {
    final text = formatCpf(newValue.text);
    return TextEditingValue(text: text, selection: TextSelection.collapsed(offset: text.length));
  }
}
