import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../app_services.dart';
import '../../l10n_gen.dart';
import '../../theme/tokens.dart';
import '../messages.dart';
import '../widgets/app_shell.dart';
import '../widgets/async_view.dart';
import '../widgets/form_card.dart';

/// After the sign-up: look for the e-mail (and resend it).
class CheckEmailScreen extends StatelessWidget {
  const CheckEmailScreen({super.key, required this.email});

  final String email;

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.checkEmailTitle,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const Icon(Icons.mark_email_unread_rounded, size: 56, color: Tokens.accent),
          const SizedBox(height: 16),
          Text(l.checkEmailBody(email), textAlign: TextAlign.center),
          const SizedBox(height: 24),
          OutlinedButton(
            onPressed: () async {
              try {
                await context.read<AppServices>().api.resendVerification(email);
                if (context.mounted) showInfo(context, l.verificationResent);
              } catch (e) {
                if (context.mounted) showError(context, e);
              }
            },
            child: Text(l.resendVerification),
          ),
          const SizedBox(height: 8),
          TextButton(onPressed: () => context.go('/login'), child: Text(l.loginButton)),
        ]),
      ),
    );
  }
}

/// Link of the verification e-mail (users.verification.link): confirms the account and leads to the login.
class VerifyEmailScreen extends StatefulWidget {
  const VerifyEmailScreen({super.key, required this.token});

  final String token;

  @override
  State<VerifyEmailScreen> createState() => _VerifyEmailScreenState();
}

class _VerifyEmailScreenState extends State<VerifyEmailScreen> {
  late final Future<void> _future = context.read<AppServices>().api.verifyEmail(widget.token);

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.verifyTitle,
        child: FutureBuilder<void>(
          future: _future,
          builder: (context, snapshot) {
            if (snapshot.connectionState != ConnectionState.done) {
              return Column(children: [
                const CircularProgressIndicator(color: Tokens.accent),
                const SizedBox(height: 16),
                Text(l.verifying),
              ]);
            }
            final ok = !snapshot.hasError;
            return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              Icon(ok ? Icons.verified_rounded : Icons.error_outline_rounded,
                  size: 56, color: ok ? Tokens.success : Tokens.error),
              const SizedBox(height: 16),
              Text(ok ? l.verified : '${l.verifyFailed} ${errorMessage(l, snapshot.error!)}',
                  key: const ValueKey('verify-result'), textAlign: TextAlign.center),
              const SizedBox(height: 24),
              FilledButton(onPressed: () => context.go('/login'), child: Text(l.loginButton)),
            ]);
          },
        ),
      ),
    );
  }
}

/// Short link expired, unknown or malformed (spec 041): CINEGATE-SHORTENER redirects here without telling which case.
class LinkExpiredScreen extends StatelessWidget {
  const LinkExpiredScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final l = AppLocalizations.of(context);
    return AppShell(
      child: FormCard(
        title: l.linkExpiredTitle,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const Icon(Icons.link_off_rounded, size: 56, color: Tokens.accent),
          const SizedBox(height: 16),
          Text(l.linkExpiredBody, textAlign: TextAlign.center),
          const SizedBox(height: 8),
          Text(l.linkExpiredHint, textAlign: TextAlign.center),
          const SizedBox(height: 24),
          FilledButton(onPressed: () => context.go('/login'), child: Text(l.loginButton)),
          const SizedBox(height: 8),
          TextButton(onPressed: () => context.go('/'), child: Text(l.goHome)),
        ]),
      ),
    );
  }
}
