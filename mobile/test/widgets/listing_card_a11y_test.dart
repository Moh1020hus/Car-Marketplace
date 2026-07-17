import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/models/listing.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/listing_card.dart';

Listing _listing() => Listing.fromJson({
      'id': 1,
      'make': 'تويوتا',
      'model': 'كورولا',
      'year': 2020,
      'priceUsd': '15000.00',
      'mileageKm': 90000,
      'city': 'دمشق',
      'boosted': false,
      'status': 'ACTIVE',
      'coverImageUrl': null,
    });

Widget _wrap(Widget child, {double textScale = 1.0}) => MaterialApp(
      theme: AppTheme.dark,
      home: MediaQuery(
        data: MediaQueryData(textScaler: TextScaler.linear(textScale)),
        child: Directionality(
          textDirection: TextDirection.rtl,
          child: Scaffold(body: child),
        ),
      ),
    );

void main() {
  test('semantics label reads as one coherent Arabic phrase', () {
    expect(
      listingSemanticsLabel(_listing()),
      'تويوتا كورولا ٢٠٢٠، ١٥٬٠٠٠ دولار، دمشق',
    );
  });

  testWidgets('grid card exposes one merged, button semantics node',
      (tester) async {
    final handle = tester.ensureSemantics();
    await tester.pumpWidget(_wrap(
      SizedBox(
        width: 200,
        height: 300,
        child: ListingGridCard(listing: _listing()),
      ),
    ));

    expect(
      find.bySemanticsLabel('تويوتا كورولا ٢٠٢٠، ١٥٬٠٠٠ دولار، دمشق'),
      findsOneWidget,
    );
    handle.dispose();
  });

  testWidgets('grid card survives 1.3x text scale without overflow',
      (tester) async {
    await tester.pumpWidget(_wrap(
      SizedBox(
        width: 200,
        height: 300,
        child: ListingGridCard(listing: _listing()),
      ),
      textScale: 1.3,
    ));
    expect(tester.takeException(), isNull);
  });

  testWidgets('row card survives 1.3x text scale without overflow',
      (tester) async {
    await tester.pumpWidget(_wrap(
      Align(
        alignment: Alignment.topCenter,
        child: ListingCard(listing: _listing()),
      ),
      textScale: 1.3,
    ));
    expect(tester.takeException(), isNull);
  });
}
