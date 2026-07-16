import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/models/dealer.dart';

void main() {
  test('Google dealer requires profile completion when contact fields are null',
      () {
    final dealer = Dealer.fromJson({
      'id': 1,
      'name': 'Google User',
      'email': 'user@example.com',
      'phone': null,
      'city': null,
      'subscriptionTier': 'FREE',
      'emailVerified': true,
      'createdAt': '2026-07-15T10:00:00Z',
    });

    expect(dealer.needsProfileCompletion, isTrue);
    expect(dealer.emailVerified, isTrue);
  });

  test('dealer profile is complete with phone and city', () {
    final dealer = Dealer.fromJson({
      'id': 1,
      'name': 'Google User',
      'email': 'user@example.com',
      'phone': '+49 123',
      'city': 'Berlin',
      'subscriptionTier': 'FREE',
      'createdAt': '2026-07-15T10:00:00Z',
    });

    expect(dealer.needsProfileCompletion, isFalse);
  });
}
