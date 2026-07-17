import 'dart:math' as math;
import 'dart:ui';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';

/// WCAG relative luminance of an opaque color.
double _luminance(Color c) {
  double channel(int v) {
    final s = v / 255.0;
    return s <= 0.03928 ? s / 12.92 : math.pow((s + 0.055) / 1.055, 2.4) as double;
  }

  return 0.2126 * channel(c.red) +
      0.7152 * channel(c.green) +
      0.0722 * channel(c.blue);
}

/// WCAG contrast ratio between two opaque colors.
double _contrast(Color a, Color b) {
  final la = _luminance(a);
  final lb = _luminance(b);
  final hi = math.max(la, lb);
  final lo = math.min(la, lb);
  return (hi + 0.05) / (lo + 0.05);
}

/// Composites a possibly-translucent foreground over an opaque background.
Color _composite(Color fg, Color bg) {
  final a = fg.opacity;
  return Color.fromARGB(
    255,
    (fg.red * a + bg.red * (1 - a)).round(),
    (fg.green * a + bg.green * (1 - a)).round(),
    (fg.blue * a + bg.blue * (1 - a)).round(),
  );
}

/// Scaffold background each theme actually paints (mirrors AppTheme._build).
Color _background(Brightness b) =>
    b == Brightness.dark ? AppColors.obsidian : const Color(0xFFF5F4F0);

void main() {
  for (final brightness in Brightness.values) {
    final theme = brightness == Brightness.dark ? AppTheme.dark : AppTheme.light;
    final semantics = theme.extension<AppSemantics>()!;
    final bg = _background(brightness);
    final name = brightness.name;

    test('$name: high/medium text emphasis meet AA (>= 4.5:1)', () {
      expect(
        _contrast(_composite(semantics.emphasisHigh, bg), bg),
        greaterThanOrEqualTo(4.5),
      );
      expect(
        _contrast(_composite(semantics.emphasisMedium, bg), bg),
        greaterThanOrEqualTo(4.5),
      );
    });

    test('$name: semantic status accents meet UI-component contrast (>= 3:1)',
        () {
      for (final accent in [
        semantics.success,
        semantics.warning,
        semantics.info,
        semantics.danger,
      ]) {
        expect(
          _contrast(_composite(accent, bg), bg),
          greaterThanOrEqualTo(3.0),
          reason: 'accent $accent on $name background',
        );
      }
    });
  }
}
