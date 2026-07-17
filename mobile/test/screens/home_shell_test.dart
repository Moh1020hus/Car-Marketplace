import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/screens/account/account_tab.dart';
import 'package:souq_sayarat/screens/home/home_tab.dart';
import 'package:souq_sayarat/screens/home_shell.dart';
import 'package:souq_sayarat/screens/saved/saved_tab.dart';
import 'package:souq_sayarat/screens/search/search_screen.dart';
import 'package:souq_sayarat/screens/sell/sell_tab.dart';
import 'package:souq_sayarat/theme.dart';

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
    // Every request fails fast so tabs settle to their empty/error state.
    ApiClient.instance =
        ApiClient(httpClient: MockClient((_) async => http.Response('', 500)));
  });

  testWidgets('the theme uses a fade-through page transition', (tester) async {
    final builder = AppTheme.dark.pageTransitionsTheme.builders;
    expect(builder[TargetPlatform.android], isA<ZoomPageTransitionsBuilder>());
    expect(builder[TargetPlatform.iOS], isA<ZoomPageTransitionsBuilder>());
  });

  testWidgets('switching tabs cross-fades and keeps every tab mounted',
      (tester) async {
    await tester.pumpWidget(MaterialApp(
      theme: AppTheme.dark,
      home: HomeShell(themeMode: ThemeMode.dark, onToggleTheme: () {}),
    ));
    await tester.pump();

    // All five tabs are in the tree at once (state preserved), each wrapped
    // in its own opacity fader.
    expect(find.byType(AnimatedOpacity), findsAtLeastNWidgets(5));
    expect(find.byType(HomeTab), findsOneWidget);
    expect(find.byType(SearchScreen), findsOneWidget);
    expect(find.byType(SellTab), findsOneWidget);
    expect(find.byType(SavedTab), findsOneWidget);
    expect(find.byType(AccountTab), findsOneWidget);

    // Tap the search destination (the nav label, not the already-mounted
    // SearchScreen title which shares the same text).
    await tester.tap(
      find.descendant(
        of: find.byType(NavigationBar),
        matching: find.text('البحث'),
      ),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 200));

    expect(find.byType(HomeTab), findsOneWidget);
    expect(find.byType(SearchScreen), findsOneWidget);
    expect(find.text('اعثر على سيارتك القادمة'), findsOneWidget);
  });
}
