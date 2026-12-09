import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../l10n_gen.dart';
import '../../theme/tokens.dart';
import '../account_validators.dart';
import '../messages.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/form_card.dart';

/// Forgot the password (spec 017): the answer is the same for any e-mail, so it never tells who has an account.
class ForgotPasswordScreen extends StatefulWidget {
  const ForgotPasswordScreen({super.key, this.email});

  final String? email;

  @override
  State<ForgotPasswordScreen> createState() => _ForgotPasswordScreenState();
}

class _ForgotPasswordScreenState extends State<ForgotPasswordScreen> {
  final _form = GlobalKey<FormState>();
  late final _email = TextEditingController(text: widget.email ?? '');
  bool _busy = false;
  bool _sent = false;

  @override
  void dispose() {
    _email.dispose();
    super.dispose();
  }

  Future<void> _send() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _busy = true);
    try {
      await context.read<AppServices>().api.forgotPassword(_email.text.trim());
      if (mounted) setState(() => _sent = true);
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.forgotTitle,
        child: Form(
          key: _form,
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            if (_sent) ...[
              const Icon(Icons.mark_email_unread_rounded, size: 56, color: Tokens.accent),
              const SizedBox(height: 16),
              Text(l.forgotSent, key: const ValueKey('forgot-sent'), textAlign: TextAlign.center),
            ] else ...[
              Text(l.forgotBody),
              const SizedBox(height: 16),
              TextFormField(
                key: const ValueKey('forgot-email'),
                controller: _email,
                keyboardType: TextInputType.emailAddress,
                autofillHints: const [AutofillHints.email],
                decoration: InputDecoration(labelText: l.emailLabel),
                validator: (v) => emailField(l, v),
                onFieldSubmitted: (_) => _send(),
              ),
              const SizedBox(height: 20),
              FilledButton(
                key: const ValueKey('forgot-submit'),
                onPressed: _busy ? null : _send,
                child: Text(l.forgotSend),
              ),
            ],
            const SizedBox(height: 12),
            TextButton(onPressed: () => context.go('/account/reset-password'), child: Text(l.haveCode)),
            TextButton(onPressed: () => context.go('/login'), child: Text(l.loginButton)),
          ]),
        ),
      ),
    );
  }
}

/// Link of the password reset e-mail (users.password-reset.link), or the code typed by the customer.
class ResetPasswordScreen extends StatefulWidget {
  const ResetPasswordScreen({super.key, required this.token});

  final String token;

  @override
  State<ResetPasswordScreen> createState() => _ResetPasswordScreenState();
}

class _ResetPasswordScreenState extends State<ResetPasswordScreen> {
  final _form = GlobalKey<FormState>();
  late final _code = TextEditingController(text: widget.token);
  final _password = TextEditingController();
  final _repeat = TextEditingController();
  bool _busy = false;
  bool _done = false;

  @override
  void dispose() {
    _code.dispose();
    _password.dispose();
    _repeat.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _busy = true);
    try {
      await context.read<AppServices>().api.resetPassword(token: _code.text.trim(), newPassword: _password.text);
      if (mounted) setState(() => _done = true);
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.resetTitle,
        child: _done
            ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                const Icon(Icons.lock_reset_rounded, size: 56, color: Tokens.success),
                const SizedBox(height: 16),
                Text(l.resetDone, key: const ValueKey('reset-done'), textAlign: TextAlign.center),
                const SizedBox(height: 24),
                FilledButton(onPressed: () => context.go('/login'), child: Text(l.loginButton)),
              ])
            : Form(
                key: _form,
                child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  Text(l.resetBody),
                  const SizedBox(height: 16),
                  if (widget.token.isEmpty) ...[
                    TextFormField(
                      key: const ValueKey('reset-code'),
                      controller: _code,
                      decoration: InputDecoration(labelText: l.codeLabel),
                      validator: (v) => requiredField(l, v),
                    ),
                    const SizedBox(height: 14),
                  ],
                  TextFormField(
                    key: const ValueKey('reset-password'),
                    controller: _password,
                    obscureText: true,
                    autofillHints: const [AutofillHints.newPassword],
                    decoration: InputDecoration(labelText: l.newPasswordLabel, helperText: l.passwordHint),
                    validator: (v) => newPasswordField(l, v),
                  ),
                  const SizedBox(height: 14),
                  TextFormField(
                    key: const ValueKey('reset-repeat'),
                    controller: _repeat,
                    obscureText: true,
                    decoration: InputDecoration(labelText: l.confirmPasswordLabel),
                    validator: (v) => v == _password.text ? null : l.passwordsDiffer,
                  ),
                  const SizedBox(height: 20),
                  FilledButton(
                    key: const ValueKey('reset-submit'),
                    onPressed: _busy ? null : _save,
                    child: Text(l.resetSave),
                  ),
                ]),
              ),
      ),
    );
  }
}

/// Link sent to the new e-mail (users.email-change.link): confirms it, also on another device (anonymous route).
class ConfirmEmailScreen extends StatefulWidget {
  const ConfirmEmailScreen({super.key, required this.token});

  final String token;

  @override
  State<ConfirmEmailScreen> createState() => _ConfirmEmailScreenState();
}

class _ConfirmEmailScreenState extends State<ConfirmEmailScreen> {
  final _code = TextEditingController();
  Future<String>? _future;

  @override
  void initState() {
    super.initState();
    if (widget.token.isNotEmpty) _future = context.read<AppServices>().api.confirmEmailChange(widget.token);
  }

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.confirmEmailTitle,
        child: _future == null
            ? Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                TextField(
                  key: const ValueKey('confirm-code'),
                  controller: _code,
                  decoration: InputDecoration(labelText: l.codeLabel),
                ),
                const SizedBox(height: 20),
                FilledButton(
                  key: const ValueKey('confirm-submit'),
                  onPressed: () {
                    if (_code.text.trim().isEmpty) return;
                    setState(() => _future = context.read<AppServices>().api.confirmEmailChange(_code.text.trim()));
                  },
                  child: Text(l.confirmEmailButton),
                ),
              ])
            : FutureBuilder<String>(
                future: _future,
                builder: (context, snapshot) {
                  if (snapshot.connectionState != ConnectionState.done) {
                    return Column(children: [
                      const CircularProgressIndicator(color: Tokens.accent),
                      const SizedBox(height: 16),
                      Text(l.confirmingEmail),
                    ]);
                  }
                  final ok = !snapshot.hasError;
                  return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                    Icon(ok ? Icons.verified_rounded : Icons.error_outline_rounded,
                        size: 56, color: ok ? Tokens.success : Tokens.error),
                    const SizedBox(height: 16),
                    Text(
                        ok
                            ? l.emailChanged(snapshot.data!)
                            : '${l.confirmEmailFailed} ${errorMessage(l, snapshot.error!)}',
                        key: const ValueKey('confirm-result'),
                        textAlign: TextAlign.center),
                    const SizedBox(height: 24),
                    FilledButton(onPressed: () => context.go('/profile'), child: Text(l.profileTitle)),
                  ]);
                },
              ),
      ),
    );
  }
}
