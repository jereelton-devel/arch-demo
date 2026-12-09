import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../l10n_gen.dart';
import '../../models/account.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import '../account_validators.dart';
import 'async_view.dart';
import 'form_card.dart';

/// E-mail of the profile (spec 017): the new e-mail waits for the confirmation sent to it; the login stays the current
/// one until then. The owner of the account never changes.
class EmailSection extends StatefulWidget {
  const EmailSection({super.key, required this.account, required this.onChanged});

  final Account account;
  final ValueChanged<Account> onChanged;

  @override
  State<EmailSection> createState() => _EmailSectionState();
}

class _EmailSectionState extends State<EmailSection> {
  final _form = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _password = TextEditingController();
  bool _busy = false;

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _request() async {
    if (!_form.currentState!.validate()) return;
    final l = AppLocalizations.of(context);
    setState(() => _busy = true);
    try {
      final account = await context
          .read<AppServices>()
          .api
          .requestEmailChange(newEmail: _email.text.trim(), currentPassword: _password.text);
      if (!mounted) return;
      _email.clear();
      _password.clear();
      widget.onChanged(account);
      showInfo(context, l.emailChangeSent(account.pendingEmail ?? ''));
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _cancel() async {
    final l = AppLocalizations.of(context);
    try {
      final account = await context.read<AppServices>().api.cancelEmailChange();
      if (!mounted) return;
      widget.onChanged(account);
      showInfo(context, l.emailPendingCanceled);
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    final pending = widget.account.pendingEmail;
    return FormCard(
      title: l.emailSectionTitle,
      subtitle: l.emailSectionCurrent(widget.account.email),
      child: Form(
        key: _form,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          if (pending != null) ...[
            Card(
              key: const ValueKey('email-pending'),
              color: Tokens.warning.withOpacity(0.12),
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 14, 8, 4),
                child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  const Icon(Icons.mark_email_unread_rounded, color: Tokens.warning),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text(l.emailPending(pending)),
                      Align(
                        alignment: Alignment.centerRight,
                        child: TextButton(
                          key: const ValueKey('email-cancel'),
                          onPressed: _cancel,
                          child: Text(l.emailPendingCancel),
                        ),
                      ),
                    ]),
                  ),
                ]),
              ),
            ),
            const SizedBox(height: 14),
          ],
          TextFormField(
            key: const ValueKey('email-new'),
            controller: _email,
            keyboardType: TextInputType.emailAddress,
            decoration: InputDecoration(labelText: l.newEmailLabel),
            validator: (v) => emailField(l, v),
          ),
          const SizedBox(height: 14),
          TextFormField(
            key: const ValueKey('email-password'),
            controller: _password,
            obscureText: true,
            autofillHints: const [AutofillHints.password],
            decoration: InputDecoration(labelText: l.currentPasswordLabel),
            validator: (v) => (v ?? '').isEmpty ? l.fieldRequired : null,
          ),
          const SizedBox(height: 20),
          FilledButton(
            key: const ValueKey('email-submit'),
            onPressed: _busy ? null : _request,
            child: Text(l.emailChangeSend),
          ),
        ]),
      ),
    );
  }
}

/// Password of the profile (spec 017): the platform ends every session, so the app logs in again here with the new
/// password (the customer stays logged in on this device).
class PasswordSection extends StatefulWidget {
  const PasswordSection({super.key, required this.account});

  final Account account;

  @override
  State<PasswordSection> createState() => _PasswordSectionState();
}

class _PasswordSectionState extends State<PasswordSection> {
  final _form = GlobalKey<FormState>();
  final _current = TextEditingController();
  final _password = TextEditingController();
  final _repeat = TextEditingController();
  bool _busy = false;

  @override
  void dispose() {
    _current.dispose();
    _password.dispose();
    _repeat.dispose();
    super.dispose();
  }

  Future<void> _change() async {
    if (!_form.currentState!.validate()) return;
    final l = AppLocalizations.of(context);
    final session = context.read<Session>();
    final newPassword = _password.text;
    setState(() => _busy = true);
    try {
      await context.read<AppServices>().api.changePassword(currentPassword: _current.text, newPassword: newPassword);
    } catch (e) {
      if (mounted) {
        setState(() => _busy = false);
        showError(context, e);
      }
      return;
    }
    try {
      await session.login(widget.account.email, newPassword);
      if (!mounted) return;
      _current.clear();
      _password.clear();
      _repeat.clear();
      showInfo(context, l.passwordChanged);
    } catch (_) {
      /*the password changed, but the new login failed: the customer logs in again*/
      await session.logout();
      if (mounted) context.go('/login?from=${Uri.encodeComponent('/profile')}');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return FormCard(
      title: l.passwordSectionTitle,
      child: Form(
        key: _form,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          TextFormField(
            key: const ValueKey('password-current'),
            controller: _current,
            obscureText: true,
            autofillHints: const [AutofillHints.password],
            decoration: InputDecoration(labelText: l.currentPasswordLabel),
            validator: (v) => (v ?? '').isEmpty ? l.fieldRequired : null,
          ),
          const SizedBox(height: 14),
          TextFormField(
            key: const ValueKey('password-new'),
            controller: _password,
            obscureText: true,
            autofillHints: const [AutofillHints.newPassword],
            decoration: InputDecoration(labelText: l.newPasswordLabel, helperText: l.passwordHint),
            validator: (v) => newPasswordField(l, v),
          ),
          const SizedBox(height: 14),
          TextFormField(
            key: const ValueKey('password-repeat'),
            controller: _repeat,
            obscureText: true,
            decoration: InputDecoration(labelText: l.confirmPasswordLabel),
            validator: (v) => v == _password.text ? null : l.passwordsDiffer,
          ),
          const SizedBox(height: 20),
          FilledButton(
            key: const ValueKey('password-submit'),
            onPressed: _busy ? null : _change,
            child: Text(l.passwordChangeSend),
          ),
        ]),
      ),
    );
  }
}
