import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:souq_sayarat/search/recent_searches.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  Future<RecentSearchesStore> store() async {
    SharedPreferences.setMockInitialValues({});
    return RecentSearchesStore(prefs: await SharedPreferences.getInstance());
  }

  test('SearchQuery round-trips through JSON', () {
    const query = SearchQuery(
      make: 'Toyota',
      city: 'دمشق',
      minPrice: 5000,
      mileagePreset: 2,
      fuelType: 'PETROL',
    );
    final restored = SearchQuery.fromJson(query.toJson());
    expect(restored.signature, query.signature);
    expect(restored.make, 'Toyota');
    expect(restored.minPrice, 5000);
    expect(restored.fuelType, 'PETROL');
  });

  test('empty queries are never stored', () async {
    final s = await store();
    await s.add(const SearchQuery());
    expect(await s.load(), isEmpty);
  });

  test('stores newest-first and de-dupes identical searches', () async {
    final s = await store();
    await s.add(const SearchQuery(make: 'Toyota'));
    await s.add(const SearchQuery(make: 'Kia'));
    await s.add(const SearchQuery(make: 'Toyota')); // moves to front

    final recent = await s.load();
    expect(recent.map((q) => q.make).toList(), ['Toyota', 'Kia']);
  });

  test('caps the history at maxEntries', () async {
    final s = await store();
    for (var i = 0; i < RecentSearchesStore.maxEntries + 3; i++) {
      await s.add(SearchQuery(make: 'Make$i'));
    }
    final recent = await s.load();
    expect(recent.length, RecentSearchesStore.maxEntries);
    // Newest first.
    expect(recent.first.make, 'Make${RecentSearchesStore.maxEntries + 2}');
  });

  test('clear wipes the history', () async {
    final s = await store();
    await s.add(const SearchQuery(make: 'Toyota'));
    await s.clear();
    expect(await s.load(), isEmpty);
  });
}
