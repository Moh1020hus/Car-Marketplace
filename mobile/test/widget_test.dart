import 'package:flutter_test/flutter_test.dart';

import 'package:souq_sayarat/main.dart';

void main() {
  testWidgets('App launches to the Home tab', (WidgetTester tester) async {
    await tester.pumpWidget(const SouqSayaratApp());
    await tester.pump();

    expect(find.text('سوق سيارات'), findsOneWidget);
    expect(find.text('الرئيسية'), findsOneWidget);
  });
}
