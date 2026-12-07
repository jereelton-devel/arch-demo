import 'package:flutter/material.dart';

import 'tokens.dart';

/// Material theme built from the tokens: every screen takes colors and fonts from here.
ThemeData buildTheme() {
  const scheme = ColorScheme.dark(
    primary: Tokens.primary,
    onPrimary: Tokens.textPrimary,
    secondary: Tokens.secondary,
    onSecondary: Tokens.textPrimary,
    tertiary: Tokens.accent,
    onTertiary: Tokens.onBright,
    error: Tokens.error,
    surface: Tokens.surface,
    onSurface: Tokens.textPrimary,
    surfaceContainerHighest: Tokens.surfaceHigh,
    outline: Tokens.divider,
  );
  final base = ThemeData(useMaterial3: true, colorScheme: scheme, fontFamily: Tokens.body);
  final text = base.textTheme.apply(bodyColor: Tokens.textPrimary, displayColor: Tokens.textPrimary);
  const display = TextStyle(fontFamily: Tokens.display, letterSpacing: 1.2, color: Tokens.textPrimary);
  return base.copyWith(
    scaffoldBackgroundColor: Tokens.background,
    textTheme: text.copyWith(
      displaySmall: display.copyWith(fontSize: 44),
      headlineMedium: display.copyWith(fontSize: 34),
      headlineSmall: display.copyWith(fontSize: 28),
      titleLarge: display.copyWith(fontSize: 24),
      bodyMedium: text.bodyMedium?.copyWith(fontSize: 15),
      bodySmall: text.bodySmall?.copyWith(color: Tokens.textSecondary),
    ),
    appBarTheme: const AppBarTheme(
      backgroundColor: Tokens.background,
      surfaceTintColor: Colors.transparent,
      elevation: 0,
    ),
    cardTheme: CardTheme(
      color: Tokens.surface,
      surfaceTintColor: Colors.transparent,
      elevation: 0,
      margin: EdgeInsets.zero,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(Tokens.radius)),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        backgroundColor: Tokens.primary,
        foregroundColor: Tokens.textPrimary,
        disabledBackgroundColor: Tokens.surfaceHigh,
        padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 16),
        shape: const StadiumBorder(),
        textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 15),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        foregroundColor: Tokens.textPrimary,
        side: const BorderSide(color: Tokens.secondary),
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14),
        shape: const StadiumBorder(),
      ),
    ),
    textButtonTheme: TextButtonThemeData(style: TextButton.styleFrom(foregroundColor: Tokens.secondary)),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: Tokens.surfaceHigh,
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(Tokens.radius),
        borderSide: BorderSide.none,
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(Tokens.radius),
        borderSide: const BorderSide(color: Tokens.secondary, width: 1.5),
      ),
      labelStyle: const TextStyle(color: Tokens.textSecondary),
    ),
    chipTheme: base.chipTheme.copyWith(
      backgroundColor: Tokens.surfaceHigh,
      side: BorderSide.none,
      shape: const StadiumBorder(),
    ),
    dividerColor: Tokens.divider,
    snackBarTheme: const SnackBarThemeData(
      backgroundColor: Tokens.surfaceHigh,
      contentTextStyle: TextStyle(color: Tokens.textPrimary),
      behavior: SnackBarBehavior.floating,
    ),
    dialogTheme: DialogTheme(
      backgroundColor: Tokens.surface,
      surfaceTintColor: Colors.transparent,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(Tokens.radius)),
    ),
  );
}
