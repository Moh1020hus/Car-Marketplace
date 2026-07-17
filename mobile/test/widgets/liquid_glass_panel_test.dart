import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/liquid_glass.dart';

BoxDecoration _decorationOf(WidgetTester tester) {
  final decorated = tester.widget<DecoratedBox>(
    find.descendant(
      of: find.byType(LiquidGlass),
      matching: find.byType(DecoratedBox),
    ),
  );
  return decorated.decoration as BoxDecoration;
}

void main() {
  testWidgets('panel recipe bakes the same tint/opacity in both themes',
      (tester) async {
    for (final (theme, isDark) in [
      (AppTheme.dark, true),
      (AppTheme.light, false),
    ]) {
      await tester.pumpWidget(
        MaterialApp(
          theme: theme,
          home: const Scaffold(
            body: LiquidGlass.panel(child: SizedBox(width: 40, height: 40)),
          ),
        ),
      );

      final fill = _decorationOf(tester).color!;
      final expectedBase = isDark ? Colors.white : AppColors.linen;
      expect(fill.value, expectedBase.withOpacity(isDark ? 0.04 : 0.72).value);

      await tester.pumpWidget(const SizedBox.shrink());
    }
  });

  testWidgets('default surface recipe differs from the panel recipe',
      (tester) async {
    await tester.pumpWidget(
      const MaterialApp(
        home: Scaffold(
          body: Column(
            children: [
              LiquidGlass(child: SizedBox(width: 20, height: 20)),
              LiquidGlass.panel(child: SizedBox(width: 20, height: 20)),
            ],
          ),
        ),
      ),
    );

    final decorations = tester
        .widgetList<DecoratedBox>(
          find.descendant(
            of: find.byType(LiquidGlass),
            matching: find.byType(DecoratedBox),
          ),
        )
        .map((d) => (d.decoration as BoxDecoration).color)
        .toList();
    expect(decorations[0], isNot(decorations[1]));
  });
}
