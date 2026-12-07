import 'package:flutter/material.dart';

/// Design tokens of the "Sala escura" identity (resources/planning/identidade-visual-frontend.md).
class Tokens {
  Tokens._();

  static const background = Color(0xFF0F0D15);
  static const surface = Color(0xFF1C1826);
  static const surfaceHigh = Color(0xFF2A2438);
  static const primary = Color(0xFFE63950);
  static const primaryDark = Color(0xFFB3243A);
  static const accent = Color(0xFFFFB627);
  static const secondary = Color(0xFF8B5CF6);
  static const info = Color(0xFF22D3EE);
  static const success = Color(0xFF2DD4A3);
  static const warning = Color(0xFFFFB627);
  static const error = Color(0xFFFF5A5F);
  static const textPrimary = Color(0xFFF4F1FA);
  static const textSecondary = Color(0xFFA39DB3);
  static const divider = Color(0xFF3A3350);
  static const onBright = Color(0xFF0F0D15);

  // seat map
  static const seatFree = Color(0xFF3A3350);
  static const seatTaken = Color(0xFF6B6480);
  static const seatSold = Color(0xFF4A2030);

  static const highlight = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [primary, secondary],
  );

  static const radius = 12.0;
  static const maxContentWidth = 1100.0;

  static const display = 'BebasNeue';
  static const body = 'Inter';
}
