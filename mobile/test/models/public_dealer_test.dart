import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/models/public_dealer.dart';

void main() {
  test('decodes the marketplace-safe dealer contract', () {
    final dealer = PublicDealer.fromJson({
      'id': 4,
      'name': 'Seller',
      'city': 'Berlin',
      'subscriptionTier': 'BASIC',
      'createdAt': '2026-07-15T10:00:00Z',
    });

    expect(dealer.id, 4);
    expect(dealer.name, 'Seller');
    expect(dealer.city, 'Berlin');
  });
}
