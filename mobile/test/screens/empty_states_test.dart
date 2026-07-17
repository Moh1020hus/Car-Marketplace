import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/screens/account/my_listings_screen.dart';
import 'package:souq_sayarat/screens/home/home_tab.dart';
import 'package:souq_sayarat/screens/messages/inbox_screen.dart';
import 'package:souq_sayarat/screens/saved/saved_tab.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/empty_state.dart';

http.Response _json(Object body) => http.Response(
      jsonEncode(body),
      200,
      headers: {'content-type': 'application/json'},
    );

Map<String, dynamic> _emptyPage() => {
      'content': const <Object>[],
      'number': 0,
      'size': 20,
      'totalElements': 0,
      'totalPages': 1,
      'first': true,
      'last': true,
      'empty': true,
    };

/// Every list endpoint returns an empty page.
MockClient _emptyApi() => MockClient((request) async => _json(_emptyPage()));

/// Every list endpoint fails, to exercise the unified error EmptyState.
MockClient _failingApi() =>
    MockClient((request) async => http.Response('boom', 500));

Widget _app(Widget child) => MaterialApp(
      theme: AppTheme.dark,
      home: Directionality(textDirection: TextDirection.rtl, child: child),
    );

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({'auth_token': 'test-token'});
  });

  testWidgets('home empty state CTA opens the sell tab', (tester) async {
    ApiClient.instance = ApiClient(httpClient: _emptyApi());
    var openedSell = 0;
    await tester.pumpWidget(_app(HomeTab(
      onOpenSearch: () {},
      onOpenSell: () => openedSell++,
      isDark: true,
      onToggleTheme: () {},
    )));
    await tester.pumpAndSettle();

    expect(find.byType(EmptyState), findsOneWidget);
    expect(find.text('كن أول من يعرض سيارته'), findsOneWidget);
    await tester.tap(find.text('كن أول من يعرض سيارته'));
    expect(openedSell, 1);
  });

  testWidgets('saved empty state CTA browses the feed', (tester) async {
    ApiClient.instance = ApiClient(httpClient: _emptyApi());
    var browsed = 0;
    await tester.pumpWidget(_app(SavedTab(onBrowse: () => browsed++)));
    await tester.pumpAndSettle();

    expect(find.byType(EmptyState), findsOneWidget);
    await tester.tap(find.text('تصفّح السيارات'));
    expect(browsed, 1);
  });

  testWidgets('my listings shows an empty state with an add CTA',
      (tester) async {
    ApiClient.instance = ApiClient(httpClient: _emptyApi());
    await tester.pumpWidget(_app(const MyListingsScreen()));
    await tester.pumpAndSettle();

    expect(find.byType(EmptyState), findsOneWidget);
    expect(find.text('إضافة إعلان'), findsOneWidget);
  });

  testWidgets('inbox shows an explanatory empty state without a CTA',
      (tester) async {
    ApiClient.instance = ApiClient(httpClient: _emptyApi());
    await tester.pumpWidget(_app(const InboxScreen()));
    await tester.pumpAndSettle();

    expect(find.byType(EmptyState), findsOneWidget);
    expect(find.text('لا توجد محادثات بعد'), findsOneWidget);
    expect(find.byType(FilledButton), findsNothing);
  });

  testWidgets('inbox error unifies on EmptyState with a retry CTA',
      (tester) async {
    ApiClient.instance = ApiClient(httpClient: _failingApi());
    await tester.pumpWidget(_app(const InboxScreen()));
    await tester.pumpAndSettle();

    expect(find.byType(EmptyState), findsOneWidget);
    expect(find.text('إعادة المحاولة'), findsOneWidget);
  });
}
