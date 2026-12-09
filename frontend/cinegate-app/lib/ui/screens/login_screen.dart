import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../api/api_error.dart';
import '../../app_services.dart';
import '../../l10n_gen.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import '../messages.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/form_card.dart';

/// Login of the customer (password grant); goes back to [from] (the page that asked for it).
class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key, this.from});

  final String? from;

  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final _form = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _password = TextEditingController();
  String? _error;
  bool _notVerified = false;
  bool _busy = false;

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _login() async {
    if (!_form.currentState!.validate()) return;
    final l = AppLocalizations.of(context);
    setState(() {
      _busy = true;
      _error = null;
      _notVerified = false;
    });
    try {
      await context.read<Session>().login(_email.text, _password.text);
      if (mounted) context.go(widget.from ?? '/');
    } on ApiError catch (e) {
      setState(() {
        _error = e.oauthError != null || e.status == 400 ? loginErrorMessage(l, e) : errorMessage(l, e);
        _notVerified = (e.message ?? '').toLowerCase().contains('not verified');
      });
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _resend() async {
    final l = AppLocalizations.of(context);
    try {
      await context.read<AppServices>().api.resendVerification(_email.text.trim());
      if (mounted) showInfo(context, l.verificationResent);
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.loginTitle,
        child: Form(
          key: _form,
          child: AutofillGroup(
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              TextFormField(
                key: const ValueKey('login-email'),
                controller: _email,
                keyboardType: TextInputType.emailAddress,
                autofillHints: const [AutofillHints.email],
                decoration: InputDecoration(labelText: l.emailLabel),
                validator: (v) => (v ?? '').trim().isEmpty ? l.fieldRequired : null,
              ),
              const SizedBox(height: 14),
              TextFormField(
                key: const ValueKey('login-password'),
                controller: _password,
                obscureText: true,
                autofillHints: const [AutofillHints.password],
                decoration: InputDecoration(labelText: l.passwordLabel),
                validator: (v) => (v ?? '').isEmpty ? l.fieldRequired : null,
                onFieldSubmitted: (_) => _login(),
              ),
              if (_error != null) ...[
                const SizedBox(height: 14),
                Text(_error!, key: const ValueKey('login-error'), style: const TextStyle(color: Tokens.error)),
              ],
              if (_notVerified)
                Align(
                  alignment: Alignment.centerLeft,
                  child: TextButton(onPressed: _resend, child: Text(l.resendVerification)),
                ),
              const SizedBox(height: 20),
              FilledButton(
                key: const ValueKey('login-submit'),
                onPressed: _busy ? null : _login,
                child: Text(l.loginButton),
              ),
              const SizedBox(height: 12),
              TextButton(
                key: const ValueKey('login-forgot'),
                onPressed: () => context.go(_email.text.trim().isEmpty
                    ? '/account/forgot-password'
                    : '/account/forgot-password?email=${Uri.encodeComponent(_email.text.trim())}'),
                child: Text(l.forgotPassword),
              ),
              TextButton(
                onPressed: () =>
                    context.go(widget.from == null ? '/sign-up' : '/sign-up?from=${Uri.encodeComponent(widget.from!)}'),
                child: Text(l.noAccount),
              ),
            ]),
          ),
        ),
      ),
    );
  }
}
