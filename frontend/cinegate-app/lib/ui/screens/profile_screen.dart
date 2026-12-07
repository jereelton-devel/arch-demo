import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../domain/formats.dart';
import '../../l10n_gen.dart';
import '../../models/account.dart';
import '../../session/session.dart';
import '../../theme/tokens.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/form_card.dart';
import '../widgets/terms_view.dart';

/// Profile of the customer: name, phone and birth date; notice and acceptance of new terms; logout.
class ProfileScreen extends StatefulWidget {
  const ProfileScreen({super.key});

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  late Future<Account> _future = _load();
  final _form = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _phone = TextEditingController();
  final _birth = TextEditingController();

  Future<Account> _load() async {
    final account = await context.read<AppServices>().api.me();
    _name.text = account.name;
    _phone.text = account.phone ?? '';
    _birth.text = account.birthDate == null ? '' : formatDate(account.birthDate!);
    return account;
  }

  @override
  void dispose() {
    _name.dispose();
    _phone.dispose();
    _birth.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    if (!_form.currentState!.validate()) return;
    final l = AppLocalizations.of(context);
    try {
      final account = await context.read<AppServices>().api.updateMe(
          name: _name.text.trim(),
          phone: _phone.text.trim(),
          birthDate: _birth.text.trim().isEmpty ? null : parseBrDate(_birth.text));
      if (!mounted) return;
      setState(() => _future = Future.value(account));
      showInfo(context, l.profileSaved);
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }

  Future<void> _acceptTerms() async {
    final l = AppLocalizations.of(context);
    final api = context.read<AppServices>().api;
    try {
      final terms = await api.terms();
      if (!mounted) return;
      await showTermsDialog(context, terms);
      final account = await api.acceptTerms(terms.version);
      if (!mounted) return;
      setState(() => _future = Future.value(account));
      showInfo(context, l.termsAccepted);
    } catch (e) {
      if (mounted) showError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: AsyncView<Account>(
        future: _future,
        onRetry: () => setState(() => _future = _load()),
        builder: (context, account) => Column(children: [
          if (account.termsUpdateAvailable)
            Padding(
              padding: const EdgeInsets.only(bottom: 20),
              child: Card(
                color: Tokens.warning.withOpacity(0.12),
                child: ListTile(
                  leading: const Icon(Icons.description_rounded, color: Tokens.warning),
                  title: Text(l.termsUpdateTitle),
                  subtitle: Text(l.termsUpdateBody),
                  trailing: FilledButton(onPressed: _acceptTerms, child: Text(l.termsRead)),
                ),
              ),
            ),
          FormCard(
            title: l.profileTitle,
            subtitle: '${account.email} · CPF ${account.document ?? '-'}',
            child: Form(
              key: _form,
              child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                TextFormField(
                  controller: _name,
                  decoration: InputDecoration(labelText: l.nameLabel),
                  validator: (v) => (v ?? '').trim().isEmpty ? l.fieldRequired : null,
                ),
                const SizedBox(height: 14),
                TextFormField(
                  controller: _phone,
                  decoration: InputDecoration(labelText: l.phoneLabel),
                  validator: (v) =>
                      (v ?? '').trim().isEmpty || RegExp(r'^\d{10,15}$').hasMatch(v!.trim()) ? null : l.invalidPhone,
                ),
                const SizedBox(height: 14),
                TextFormField(
                  controller: _birth,
                  decoration: InputDecoration(labelText: l.birthLabel),
                  validator: (v) =>
                      (v ?? '').trim().isEmpty || parseBrDate(v!) != null ? null : l.invalidDate,
                ),
                const SizedBox(height: 20),
                FilledButton(onPressed: _save, child: Text(l.save)),
                const SizedBox(height: 12),
                OutlinedButton.icon(
                  icon: const Icon(Icons.logout_rounded),
                  label: Text(l.navLogout),
                  onPressed: () async {
                    await context.read<Session>().logout();
                    if (context.mounted) context.go('/');
                  },
                ),
              ]),
            ),
          ),
        ]),
      ),
    );
  }
}

