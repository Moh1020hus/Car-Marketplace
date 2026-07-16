import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/models/listing.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/listing_card.dart';

void main() {
  testWidgets('grid card renders metadata without overflowing', (tester) async {
    final listing = Listing(
      id: 1,
      make: 'Volkswagen',
      model: 'Jetta',
      year: 2005,
      priceUsd: '1100.00',
      mileageKm: 190489,
      city: 'Berlin',
      boosted: true,
      status: 'ACTIVE',
      coverImageUrl: null,
    );

    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.dark,
        home: Scaffold(
          body: Center(
            child: SizedBox(
              width: 158,
              height: 232,
              child: ListingGridCard(listing: listing, onTap: () {}),
            ),
          ),
        ),
      ),
    );

    expect(find.text('Volkswagen Jetta'), findsOneWidget);
    expect(find.text('190,489 كم • 2005'), findsOneWidget);
    expect(find.text('Berlin'), findsOneWidget);
    expect(find.text('\u0645\u0645\u064a\u0632'), findsOneWidget);
    expect(find.byIcon(Icons.bolt_rounded), findsNothing);
    expect(tester.takeException(), isNull);
  });
}
