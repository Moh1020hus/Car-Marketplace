import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/models/listing.dart';

void main() {
  test('decodes mileage metadata for feed cards', () {
    final listing = Listing.fromJson({
      'id': 9,
      'make': 'Volkswagen',
      'model': 'Jetta',
      'year': 2005,
      'priceUsd': 1100,
      'mileageKm': 190489,
      'city': 'Berlin',
      'boosted': false,
      'status': 'ACTIVE',
      'coverImageUrl': null,
    });

    expect(listing.mileageKm, 190489);
  });
}
