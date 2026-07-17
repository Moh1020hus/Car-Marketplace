import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/screens/home/home_tab.dart';
import 'package:souq_sayarat/screens/listing/listing_detail_screen.dart';
import 'package:souq_sayarat/theme.dart';

http.Response _json(Object body) => http.Response(
      jsonEncode(body),
      200,
      headers: {'content-type': 'application/json'},
    );

Map<String, dynamic> _listing(int id, {bool boosted = false}) => {
      'id': id,
      'make': 'Toyota',
      'model': 'Corolla',
      'year': 2020,
      'priceUsd': '25000.00',
      'mileageKm': 120000,
      'city': 'دمشق',
      'boosted': boosted,
      'status': 'ACTIVE',
      'coverImageUrl': null,
    };

Map<String, dynamic> _page(List<Map<String, dynamic>> content) => {
      'content': content,
      'number': 0,
      'size': 20,
      'totalElements': content.length,
      'totalPages': 1,
      'first': true,
      'last': true,
      'empty': content.isEmpty,
    };

/// Detail with a 3-image gallery. Image URLs are empty so ListingPhoto
/// renders its placeholder instead of mounting network machinery.
MockClient _mockApi() => MockClient((request) async {
      await Future<void>.delayed(const Duration(milliseconds: 30));
      final path = request.url.path;
      if (RegExp(r'/api/listings/\d+/images$').hasMatch(path)) {
        return _json([
          {'id': 1, 'url': ''},
          {'id': 2, 'url': ''},
          {'id': 3, 'url': ''},
        ]);
      }
      if (RegExp(r'/api/listings/\d+$').hasMatch(path)) {
        return _json({
          'id': 1,
          'dealerId': 7,
          'make': 'Toyota',
          'model': 'Corolla',
          'year': 2020,
          'priceUsd': '25000.00',
          'mileageKm': 120000,
          'city': 'دمشق',
          'description': null,
          'condition': null,
          'fuelType': null,
          'transmission': null,
          'bodyType': null,
          'status': 'ACTIVE',
          'boosted': false,
        });
      }
      if (path.contains('/api/dealers/')) {
        return _json({
          'id': 7,
          'name': 'معرض الشام',
          'city': 'دمشق',
          'subscriptionTier': 'FREE',
          'createdAt': '2026-01-01T00:00:00Z',
        });
      }
      if (path.endsWith('/api/conversations')) {
        return _json(_page(const []));
      }
      return _json(_page([_listing(1, boosted: true), _listing(2)]));
    });

Widget _app(Widget child) => MaterialApp(
      theme: AppTheme.dark,
      home: Directionality(textDirection: TextDirection.rtl, child: child),
    );

Finder _hero(String tag) =>
    find.byWidgetPredicate((w) => w is Hero && w.tag == tag);

Future<void> _pumpUntilData(WidgetTester tester) async {
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 600));
  await tester.pump();
}

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    ApiClient.instance = ApiClient(httpClient: _mockApi());
  });

  testWidgets('detail keeps one hero target from loading through data',
      (tester) async {
    await tester.pumpWidget(
      _app(const ListingDetailScreen(listingId: 1, heroTag: 'feed-1')),
    );
    await tester.pump();

    // While loading, the Hero cover is already in place for the flight.
    expect(_hero('feed-1'), findsOneWidget);

    await tester.pump(const Duration(milliseconds: 600));
    await tester.pump();

    // After data it lives on the first gallery image.
    expect(_hero('feed-1'), findsOneWidget);
  });

  testWidgets('gallery shows counter and animated dots for 3 images',
      (tester) async {
    await tester.pumpWidget(
      _app(const ListingDetailScreen(listingId: 1, heroTag: 'feed-1')),
    );
    await _pumpUntilData(tester);

    expect(find.text('1/3'), findsOneWidget);
    final dots = find.byKey(const Key('galleryDots'));
    expect(dots, findsOneWidget);
    expect(
      find.descendant(of: dots, matching: find.byType(AnimatedContainer)),
      findsNWidgets(3),
    );
  });

  testWidgets(
      'tap opens fullscreen viewer; paging there drives the inline gallery',
      (tester) async {
    await tester.pumpWidget(
      _app(const ListingDetailScreen(listingId: 1, heroTag: 'feed-1')),
    );
    await _pumpUntilData(tester);

    await tester.tap(find.byKey(const Key('galleryImage-0')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 250));

    expect(find.byType(InteractiveViewer), findsOneWidget);

    // Advance one page in the viewer. The fullscreen route was pushed last,
    // so its PageView is the last in the tree; advancing to the next page
    // in this horizontal PageView is a leftward drag.
    await tester.drag(find.byType(PageView).last, const Offset(-600, 0));
    await tester.pumpAndSettle();

    // While the viewer is open its counter reads 2/3, and onPageChanged has
    // already advanced the inline gallery underneath — both now read 2/3.
    expect(find.text('2/3'), findsWidgets);

    await tester.tap(find.byIcon(Icons.close_rounded));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 250));

    expect(find.byType(InteractiveViewer), findsNothing);
    // The inline gallery kept the viewer's page.
    expect(find.text('2/3'), findsOneWidget);
  });

  testWidgets('fullscreen viewer dismisses on swipe-down', (tester) async {
    await tester.pumpWidget(
      _app(const ListingDetailScreen(listingId: 1, heroTag: 'feed-1')),
    );
    await _pumpUntilData(tester);

    await tester.tap(find.byKey(const Key('galleryImage-0')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 250));
    expect(find.byType(InteractiveViewer), findsOneWidget);

    await tester.drag(find.byType(InteractiveViewer), const Offset(0, 320));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 300));

    expect(find.byType(InteractiveViewer), findsNothing);
  });

  testWidgets('home cards carry per-surface hero tags', (tester) async {
    await tester.pumpWidget(_app(HomeTab(
      onOpenSearch: () {},
      onOpenSell: () {},
      isDark: true,
      onToggleTheme: () {},
    )));
    await _pumpUntilData(tester);

    expect(_hero('boosted-1'), findsOneWidget);
    expect(_hero('feed-1'), findsOneWidget);
    expect(_hero('feed-2'), findsOneWidget);
  });
}
