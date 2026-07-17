import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/empty_state.dart';

Widget _wrap(ThemeData theme, Widget child) => MaterialApp(
      theme: theme,
      home: Directionality(
        textDirection: TextDirection.rtl,
        child: Scaffold(body: child),
      ),
    );

void main() {
  testWidgets('renders icon, title, subtitle and a working CTA in both themes',
      (tester) async {
    for (final theme in [AppTheme.dark, AppTheme.light]) {
      var tapped = 0;
      await tester.pumpWidget(_wrap(
        theme,
        EmptyState(
          icon: Icons.favorite_rounded,
          title: 'مرآب أحلامك فارغ',
          subtitle: 'احفظ السيارات التي تعجبك.',
          ctaLabel: 'تصفّح السيارات',
          ctaIcon: Icons.search_rounded,
          onCta: () => tapped++,
        ),
      ));

      expect(find.text('مرآب أحلامك فارغ'), findsOneWidget);
      expect(find.text('احفظ السيارات التي تعجبك.'), findsOneWidget);
      expect(find.text('تصفّح السيارات'), findsOneWidget);

      await tester.tap(find.text('تصفّح السيارات'));
      expect(tapped, 1);

      await tester.pumpWidget(const SizedBox.shrink());
    }
  });

  testWidgets('omits the CTA when no label is given', (tester) async {
    await tester.pumpWidget(_wrap(
      AppTheme.dark,
      const EmptyState(
        icon: Icons.forum_rounded,
        title: 'لا توجد محادثات بعد',
        subtitle: 'ستظهر محادثاتك هنا.',
      ),
    ));

    expect(find.byType(FilledButton), findsNothing);
    expect(find.text('لا توجد محادثات بعد'), findsOneWidget);
  });

  testWidgets('uses the action escape hatch when provided', (tester) async {
    await tester.pumpWidget(_wrap(
      AppTheme.dark,
      EmptyState(
        icon: Icons.directions_car_filled_rounded,
        title: 'مستعد للبيع؟',
        subtitle: 'أنشئ إعلاناً.',
        ctaLabel: 'ignored when action is set',
        action: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            FilledButton(onPressed: () {}, child: const Text('إضافة إعلان')),
            OutlinedButton(onPressed: () {}, child: const Text('إعلاناتي')),
          ],
        ),
      ),
    ));

    expect(find.text('إضافة إعلان'), findsOneWidget);
    expect(find.text('إعلاناتي'), findsOneWidget);
    expect(find.text('ignored when action is set'), findsNothing);
  });
}
