import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/listing_image.dart';
import 'package:souq_sayarat/widgets/skeleton.dart';

Widget _wrap(Widget child) => MaterialApp(
      theme: AppTheme.dark,
      home: Scaffold(body: Center(child: child)),
    );

void main() {
  testWidgets('missing URL renders the car placeholder, no network image',
      (tester) async {
    await tester.pumpWidget(
      _wrap(const ListingPhoto(url: null, width: 94, height: 94)),
    );

    expect(find.byType(CarPlaceholder), findsOneWidget);
    expect(find.byType(CachedNetworkImage), findsNothing);
  });

  testWidgets(
      'wires slot decode width, skeleton placeholder, and error fallback',
      (tester) async {
    // Build the configuration without mounting CachedNetworkImage (whose
    // cache manager needs platform plugins unavailable under flutter_test).
    late CachedNetworkImage image;
    await tester.pumpWidget(_wrap(Builder(builder: (context) {
      image = const ListingPhoto(
        url: 'https://example.com/car.jpg',
        width: 94,
        height: 94,
        memCacheWidth: ListingPhotoSizes.rowThumb,
      ).build(context) as CachedNetworkImage;
      return const SizedBox.shrink();
    })));

    expect(image.imageUrl, 'https://example.com/car.jpg');
    expect(image.memCacheWidth, ListingPhotoSizes.rowThumb);
    expect(image.fadeInDuration, const Duration(milliseconds: 200));

    // While loading: a static skeleton box.
    await tester.pumpWidget(_wrap(Builder(
      builder: (context) => image.placeholder!(context, image.imageUrl),
    )));
    expect(find.byType(SkeletonBox), findsOneWidget);

    // On error: the shared car placeholder.
    await tester.pumpWidget(_wrap(Builder(
      builder: (context) =>
          image.errorWidget!(context, image.imageUrl, Exception('boom')),
    )));
    expect(find.byType(CarPlaceholder), findsOneWidget);
  });
}
