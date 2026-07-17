import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/screens/search/search_screen.dart';
import 'package:souq_sayarat/search/recent_searches.dart';
import 'package:souq_sayarat/theme.dart';

http.Response _page(int total) => http.Response(
      jsonEncode({
        'content': [
          for (var i = 0; i < (total > 3 ? 3 : total); i++)
            {
              'id': i + 1,
              'make': 'Toyota',
              'model': 'Corolla',
              'year': 2020,
              'priceUsd': '25000.00',
              'mileageKm': 90000,
              'city': 'دمشق',
              'boosted': false,
              'status': 'ACTIVE',
              'coverImageUrl': null,
            }
        ],
        'number': 0,
        'size': 20,
        'totalElements': total,
        'totalPages': 1,
        'first': true,
        'last': true,
        'empty': total == 0,
      }),
      200,
      headers: {'content-type': 'application/json'},
    );

Widget _app(Widget child) => MaterialApp(
      theme: AppTheme.dark,
      home: Directionality(textDirection: TextDirection.rtl, child: child),
    );

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    SharedPreferences.setMockInitialValues({});
    ApiClient.instance =
        ApiClient(httpClient: MockClient((_) async => _page(124)));
  });

  Future<RecentSearchesStore> freshStore() async =>
      RecentSearchesStore(prefs: await SharedPreferences.getInstance());

  testWidgets('active-filter chip clears its filter and re-runs the search',
      (tester) async {
    tester.view.physicalSize = const Size(600, 1100);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(
        _app(SearchScreen(recentSearchesStore: await freshStore())));
    await tester.pumpAndSettle();

    await tester.enterText(find.byType(TextField).first, 'Toyota');
    await tester.tap(find.text('البحث عن سيارات'));
    await tester.pumpAndSettle();

    // Result count is rendered with Arabic-Indic digits.
    expect(find.text('١٢٤ نتيجة'), findsOneWidget);
    // The active-filter chip for the make term is shown and clearable.
    expect(find.byType(InputChip), findsWidgets);
    expect(find.text('Toyota'), findsWidgets);

    await tester.tap(find.byIcon(Icons.close_rounded).first);
    await tester.pumpAndSettle();

    final makeField = tester.widget<TextField>(find.byType(TextField).first);
    expect(makeField.controller!.text, isEmpty);
  });

  testWidgets('a completed search is stored and re-runnable from recents',
      (tester) async {
    tester.view.physicalSize = const Size(600, 1100);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final store = await freshStore();
    await tester.pumpWidget(_app(SearchScreen(recentSearchesStore: store)));
    await tester.pumpAndSettle();

    await tester.enterText(find.byType(TextField).first, 'Kia');
    await tester.tap(find.text('البحث عن سيارات'));
    await tester.pumpAndSettle();

    // Persisted for next time.
    final saved = await store.load();
    expect(saved.single.make, 'Kia');
  });
}
