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
    expect(find.byType(RangeSlider), findsNothing);
    expect(find.byType(DropdownButtonFormField<int>), findsNothing);
    expect(find.byKey(const Key('minPriceInput')), findsOneWidget);
    expect(find.byKey(const Key('maxPriceInput')), findsOneWidget);
    expect(find.byKey(const Key('minYearInput')), findsOneWidget);
    expect(find.byKey(const Key('maxYearInput')), findsOneWidget);
    expect(find.byKey(const Key('manualMileageInput')), findsOneWidget);
    expect(find.byKey(const Key('mileagePresetGrid')), findsOneWidget);

    final minPriceField =
        tester.widget<TextField>(find.byKey(const Key('minPriceInput')));
    expect(
      minPriceField.keyboardType,
      const TextInputType.numberWithOptions(decimal: false, signed: false),
    );

    expect(minPriceField.decoration?.suffixText, r'$');
    await tester.enterText(
      find.byKey(const Key('minPriceInput')),
      '15000',
    );
    final priceEditable = tester.widget<EditableText>(
      find.descendant(
        of: find.byKey(const Key('minPriceInput')),
        matching: find.byType(EditableText),
      ),
    );
    expect(priceEditable.controller.text, '15,000');

    await tester.enterText(find.byKey(const Key('minYearInput')), '20155');
    final yearEditable = tester.widget<EditableText>(
      find.descendant(
        of: find.byKey(const Key('minYearInput')),
        matching: find.byType(EditableText),
      ),
    );
    expect(yearEditable.controller.text, '2015');

    final mileageField =
        tester.widget<TextField>(find.byKey(const Key('manualMileageInput')));
    expect(mileageField.decoration?.suffixIcon, isNotNull);
    expect(find.text('كم'), findsOneWidget);
    expect(mileageField.textAlign, TextAlign.right);

    final mileageGrid =
        tester.widget<GridView>(find.byKey(const Key('mileagePresetGrid')));
    final gridDelegate =
        mileageGrid.gridDelegate as SliverGridDelegateWithFixedCrossAxisCount;
    expect(gridDelegate.crossAxisCount, 2);
    expect(tester.takeException(), isNull);
  });
}
