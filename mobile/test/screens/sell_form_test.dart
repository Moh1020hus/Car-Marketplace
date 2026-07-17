import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/screens/listing/add_edit_listing_screen.dart';
import 'package:souq_sayarat/theme.dart';

http.Response _json(Object body) => http.Response(
      jsonEncode(body),
      200,
      headers: {'content-type': 'application/json'},
    );

MockClient _editApi() => MockClient((request) async {
      final path = request.url.path;
      if (request.method == 'GET' &&
          RegExp(r'/api/listings/\d+/images$').hasMatch(path)) {
        return _json([
          {'id': 1, 'url': ''},
          {'id': 2, 'url': ''},
        ]);
      }
      if (request.method == 'GET' &&
          RegExp(r'/api/listings/\d+$').hasMatch(path)) {
        return _json({
          'id': 5,
          'dealerId': 7,
          'make': 'Toyota',
          'model': 'Corolla',
          'year': 2020,
          'priceUsd': '25000.00',
          'mileageKm': 90000,
          'city': 'دمشق',
          'description': 'وصف',
          'condition': 'USED',
          'fuelType': 'PETROL',
          'transmission': 'AUTOMATIC',
          'bodyType': 'SEDAN',
          'status': 'ACTIVE',
          'boosted': false,
        });
      }
      // PUT save / reorder
      return _json({'id': 5});
    });

Widget _app(Widget child) => MaterialApp(
      theme: AppTheme.dark,
      home: Directionality(textDirection: TextDirection.rtl, child: child),
    );

/// A tall viewport so the whole Stepper (including its submit control) fits
/// without scrolling.
void _useTallView(WidgetTester tester) {
  tester.view.physicalSize = const Size(800, 2200);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.resetPhysicalSize);
  addTearDown(tester.view.resetDevicePixelRatio);
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({'auth_token': 't'});
  });

  testWidgets('shows a completeness counter that counts down as fields fill',
      (tester) async {
    ApiClient.instance =
        ApiClient(httpClient: MockClient((_) async => _json({})));
    await tester.pumpWidget(_app(const AddEditListingScreen()));
    await tester.pump();

    // Six required fields, all empty.
    expect(find.text('٦ حقول متبقية'), findsOneWidget);

    await tester.enterText(find.byType(TextFormField).first, 'Toyota');
    await tester.pump();
    expect(find.text('٥ حقول متبقية'), findsOneWidget);
  });

  testWidgets('reveals inline validation errors when submitting empty',
      (tester) async {
    _useTallView(tester);
    ApiClient.instance =
        ApiClient(httpClient: MockClient((_) async => _json({})));
    await tester.pumpWidget(_app(const AddEditListingScreen()));
    await tester.pump();

    expect(find.text('مطلوب'), findsNothing);
    await tester.tap(find.text('متابعة'));
    await tester.pump();
    expect(find.text('مطلوب'), findsWidgets);
  });

  testWidgets('editing flow: cover badge, then publish success screen',
      (tester) async {
    _useTallView(tester);
    ApiClient.instance = ApiClient(httpClient: _editApi());
    await tester.pumpWidget(_app(const AddEditListingScreen(listingId: 5)));
    await tester.pumpAndSettle();

    // Jump to the images step via its header (editing allows step taps).
    await tester.tap(find.text('الصور'));
    await tester.pumpAndSettle();

    // The first image tile carries the cover badge.
    expect(find.text('الغلاف'), findsOneWidget);

    await tester.tap(find.text('نشر الإعلان'));
    await tester.pumpAndSettle();

    expect(find.text('تم نشر إعلانك'), findsOneWidget);
    expect(find.text('عرض الإعلان'), findsOneWidget);
  });
}
