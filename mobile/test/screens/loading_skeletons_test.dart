import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/screens/account/my_listings_screen.dart';
import 'package:souq_sayarat/screens/home/home_tab.dart';
import 'package:souq_sayarat/screens/listing/listing_detail_screen.dart';
import 'package:souq_sayarat/screens/messages/conversation_screen.dart';
import 'package:souq_sayarat/screens/messages/inbox_screen.dart';
import 'package:souq_sayarat/screens/saved/saved_tab.dart';
import 'package:souq_sayarat/screens/search/search_screen.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/listing_card.dart';
import 'package:souq_sayarat/widgets/skeleton.dart';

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

/// Routes every API call the loading screens make, each with a short delay
/// so tests can observe the pending (skeleton) frame deterministically.
MockClient _mockApi() => MockClient((request) async {
      await Future<void>.delayed(const Duration(milliseconds: 60));
      final path = request.url.path;
      if (RegExp(r'/api/listings/\d+/images$').hasMatch(path)) {
        return _json(const <Object>[]);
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
      if (RegExp(r'/api/conversations/\d+/messages$').hasMatch(path)) {
        return _json(_page([
          {'id': 1, 'mine': true, 'body': 'مرحباً، هل السيارة متاحة؟'},
          {'id': 2, 'mine': false, 'body': 'أهلاً، نعم متاحة'},
        ]));
      }
      if (path.endsWith('/api/conversations')) {
        return _json(_page([
          {
            'id': 1,
            'listingMake': 'Toyota',
            'listingModel': 'Corolla',
            'otherPartyName': 'أحمد',
            'lastMessagePreview': 'أهلاً، نعم متاحة',
            'unreadCount': 2,
          },
        ]));
      }
      if (path.endsWith('/api/saved-listings')) {
        return _json(_page([
          {'listing': _listing(3)},
        ]));
      }
      // /api/listings, /api/listings/recommended, /api/listings/mine
      return _json(_page([_listing(1, boosted: true), _listing(2)]));
    });

Widget _app(Widget child) => MaterialApp(
      theme: AppTheme.dark,
      home: Directionality(
        textDirection: TextDirection.rtl,
        child: child,
      ),
    );

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({'auth_token': 'test-token'});
    ApiClient.instance = ApiClient(httpClient: _mockApi());
  });

  testWidgets('home feed shows skeleton slivers, then real cards',
      (tester) async {
    await tester.pumpWidget(_app(HomeTab(
      onOpenSearch: () {},
      onOpenSell: () {},
      isDark: true,
      onToggleTheme: () {},
    )));
    await tester.pump();

    expect(find.byType(Shimmer), findsWidgets);
    expect(find.byType(SkeletonGridCard), findsWidgets);
    // The search stub stays interactive above the skeleton.
    expect(find.text('ابحث عن الماركة أو الطراز أو المدينة...'),
        findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);

    await tester.pump(const Duration(milliseconds: 300)); // resolve future
    // Let the AnimatedSwitcher dissolve (200 ms) fully replace the skeleton.
    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump();

    expect(find.byType(SkeletonGridCard), findsNothing);
    expect(find.byType(ListingGridCard), findsWidgets);
  });

  testWidgets('search shows skeleton rows while searching, then results',
      (tester) async {
    await tester.pumpWidget(_app(const SearchScreen()));

    await tester.tap(find.text('البحث عن سيارات'));
    await tester.pump();

    expect(find.byType(Shimmer), findsOneWidget);
    expect(find.byType(SkeletonListTile), findsWidgets);

    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump();

    expect(find.byType(SkeletonListTile), findsNothing);
    // Lazy ListView only builds what's near the viewport — assert presence,
    // not an exact count.
    expect(find.byType(ListingCard), findsWidgets);
    expect(find.text('٢ نتيجة'), findsOneWidget); // Arabic-Indic digit
  });

  testWidgets('listing detail shows SkeletonDetail, then content',
      (tester) async {
    await tester.pumpWidget(_app(const ListingDetailScreen(listingId: 1)));
    await tester.pump();

    expect(find.byType(SkeletonDetail), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);

    await tester.pump(const Duration(milliseconds: 600));
    await tester.pump();

    expect(find.byType(SkeletonDetail), findsNothing);
    expect(find.text('2020 Toyota Corolla'), findsOneWidget);
    expect(find.text('مراسلة البائع'), findsOneWidget);
  });

  testWidgets('saved tab shows skeleton tiles, then saved cards',
      (tester) async {
    await tester.pumpWidget(_app(const SavedTab()));
    await tester.pump();

    expect(find.byType(SkeletonListTile), findsWidgets);
    expect(find.byType(CircularProgressIndicator), findsNothing);

    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump();

    expect(find.byType(SkeletonListTile), findsNothing);
    expect(find.byType(ListingCard), findsOneWidget);
  });

  testWidgets('my listings shows skeleton tiles, then listing cards',
      (tester) async {
    await tester.pumpWidget(_app(const MyListingsScreen()));
    await tester.pump();

    expect(find.byType(SkeletonListTile), findsWidgets);

    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump();

    expect(find.byType(SkeletonListTile), findsNothing);
    expect(find.text('تعديل'), findsWidgets);
  });

  testWidgets('inbox shows skeleton conversation tiles, then rows',
      (tester) async {
    await tester.pumpWidget(_app(const InboxScreen()));
    await tester.pump();

    expect(find.byType(SkeletonConversationTile), findsWidgets);

    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump();

    expect(find.byType(SkeletonConversationTile), findsNothing);
    expect(find.text('أحمد'), findsOneWidget);
  });

  testWidgets('conversation shows bubble skeletons, then messages',
      (tester) async {
    await tester.pumpWidget(_app(const ConversationScreen(
      conversationId: 1,
      title: 'أحمد',
    )));
    await tester.pump();

    expect(find.byType(SkeletonMessageBubble), findsWidgets);

    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump();

    expect(find.byType(SkeletonMessageBubble), findsNothing);
    expect(find.text('مرحباً، هل السيارة متاحة؟'), findsOneWidget);
  });
}
