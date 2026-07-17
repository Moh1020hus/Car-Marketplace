import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/status_chip.dart';

Color _borderColor(WidgetTester tester) {
  final container = tester.widget<Container>(
    find.descendant(
      of: find.byType(StatusChip),
      matching: find.byType(Container),
    ),
  );
  final decoration = container.decoration! as BoxDecoration;
  return (decoration.border! as Border).top.color;
}

void main() {
  testWidgets('renders label, icon, and the tone accent in both themes',
      (tester) async {
    for (final theme in [AppTheme.dark, AppTheme.light]) {
      await tester.pumpWidget(
        MaterialApp(
          theme: theme,
          home: const Scaffold(
            body: Center(
              child: StatusChip(
                label: 'نشط',
                tone: StatusTone.success,
                icon: Icons.check_circle_rounded,
              ),
            ),
          ),
        ),
      );

      expect(find.text('نشط'), findsOneWidget);
      expect(find.byIcon(Icons.check_circle_rounded), findsOneWidget);

      final expected = theme.extension<AppSemantics>()!.success;
      expect(_borderColor(tester), expected.withOpacity(0.45));

      await tester.pumpWidget(const SizedBox.shrink());
    }
  });

  testWidgets('each tone maps to its semantic accent', (tester) async {
    final semantics = AppTheme.dark.extension<AppSemantics>()!;
    final expected = {
      StatusTone.success: semantics.success,
      StatusTone.warning: semantics.warning,
      StatusTone.info: semantics.info,
      StatusTone.danger: semantics.danger,
      StatusTone.neutral: semantics.emphasisMedium,
    };

    for (final entry in expected.entries) {
      await tester.pumpWidget(
        MaterialApp(
          theme: AppTheme.dark,
          home: Scaffold(
            body: Center(child: StatusChip(label: 'x', tone: entry.key)),
          ),
        ),
      );
      expect(_borderColor(tester), entry.value.withOpacity(0.45));
      await tester.pumpWidget(const SizedBox.shrink());
    }
  });
}
