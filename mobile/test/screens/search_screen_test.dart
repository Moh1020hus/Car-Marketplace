import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/screens/search/search_screen.dart';
import 'package:souq_sayarat/theme.dart';

void main() {
  testWidgets(
      'search keeps primary actions visible and groups advanced filters',
      (tester) async {
    tester.view.physicalSize = const Size(550, 997);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.dark,
        home: const Directionality(
          textDirection: TextDirection.rtl,
          child: SearchScreen(),
        ),
      ),
    );

    expect(find.text('البحث عن سيارات'), findsOneWidget);
    expect(find.text('فلاتر متقدمة'), findsOneWidget);
    expect(find.text('نوع الوقود'), findsNothing);
    expect(tester.takeException(), isNull);

    await tester.tap(find.text('فلاتر متقدمة'));
    await tester.pumpAndSettle();

    expect(find.text('نوع الوقود'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}
