import 'dart:convert';

import 'package:shared_preferences/shared_preferences.dart';

/// A re-runnable snapshot of the search form: the free-text fields, the
/// advanced numeric ranges, and the enum selections.
class SearchQuery {
  final String? make;
  final String? model;
  final String? city;
  final int? minPrice;
  final int? maxPrice;
  final int? minYear;
  final int? maxYear;
  final int? minMileage;
  final int? maxMileage;
  final int? mileagePreset;
  final String? condition;
  final String? fuelType;
  final String? transmission;
  final String? bodyType;

  const SearchQuery({
    this.make,
    this.model,
    this.city,
    this.minPrice,
    this.maxPrice,
    this.minYear,
    this.maxYear,
    this.minMileage,
    this.maxMileage,
    this.mileagePreset,
    this.condition,
    this.fuelType,
    this.transmission,
    this.bodyType,
  });

  bool get isEmpty =>
      (make == null || make!.isEmpty) &&
      (model == null || model!.isEmpty) &&
      (city == null || city!.isEmpty) &&
      minPrice == null &&
      maxPrice == null &&
      minYear == null &&
      maxYear == null &&
      minMileage == null &&
      maxMileage == null &&
      mileagePreset == null &&
      condition == null &&
      fuelType == null &&
      transmission == null &&
      bodyType == null;

  /// Stable identity used to de-duplicate recent searches.
  String get signature => jsonEncode(toJson());

  Map<String, dynamic> toJson() => {
        if (make != null && make!.isNotEmpty) 'make': make,
        if (model != null && model!.isNotEmpty) 'model': model,
        if (city != null && city!.isNotEmpty) 'city': city,
        if (minPrice != null) 'minPrice': minPrice,
        if (maxPrice != null) 'maxPrice': maxPrice,
        if (minYear != null) 'minYear': minYear,
        if (maxYear != null) 'maxYear': maxYear,
        if (minMileage != null) 'minMileage': minMileage,
        if (maxMileage != null) 'maxMileage': maxMileage,
        if (mileagePreset != null) 'mileagePreset': mileagePreset,
        if (condition != null) 'condition': condition,
        if (fuelType != null) 'fuelType': fuelType,
        if (transmission != null) 'transmission': transmission,
        if (bodyType != null) 'bodyType': bodyType,
      };

  factory SearchQuery.fromJson(Map<String, dynamic> json) => SearchQuery(
        make: json['make'] as String?,
        model: json['model'] as String?,
        city: json['city'] as String?,
        minPrice: (json['minPrice'] as num?)?.toInt(),
        maxPrice: (json['maxPrice'] as num?)?.toInt(),
        minYear: (json['minYear'] as num?)?.toInt(),
        maxYear: (json['maxYear'] as num?)?.toInt(),
        minMileage: (json['minMileage'] as num?)?.toInt(),
        maxMileage: (json['maxMileage'] as num?)?.toInt(),
        mileagePreset: (json['mileagePreset'] as num?)?.toInt(),
        condition: json['condition'] as String?,
        fuelType: json['fuelType'] as String?,
        transmission: json['transmission'] as String?,
        bodyType: json['bodyType'] as String?,
      );
}

/// Persists the most recent search queries (newest first, capped, de-duped)
/// in shared preferences so a returning user can re-run a past search.
class RecentSearchesStore {
  RecentSearchesStore({SharedPreferences? prefs}) : _injectedPrefs = prefs;

  static const _key = 'recent_searches_v1';
  static const maxEntries = 6;

  final SharedPreferences? _injectedPrefs;

  Future<SharedPreferences> get _prefs async =>
      _injectedPrefs ?? await SharedPreferences.getInstance();

  // All methods swallow storage failures (e.g. no plugin in a plain unit
  // test) — recent searches are a convenience, never worth breaking search.

  Future<List<SearchQuery>> load() async {
    try {
      final raw = (await _prefs).getStringList(_key) ?? const [];
      return raw
          .map((entry) {
            try {
              return SearchQuery.fromJson(
                  jsonDecode(entry) as Map<String, dynamic>);
            } catch (_) {
              return null;
            }
          })
          .whereType<SearchQuery>()
          .toList();
    } catch (_) {
      return const [];
    }
  }

  Future<void> add(SearchQuery query) async {
    if (query.isEmpty) return;
    try {
      final current = await load();
      final deduped = [
        query,
        ...current.where((q) => q.signature != query.signature),
      ].take(maxEntries).toList();
      await (await _prefs).setStringList(
        _key,
        deduped.map((q) => q.signature).toList(),
      );
    } catch (_) {
      // ignore
    }
  }

  Future<void> clear() async {
    try {
      await (await _prefs).remove(_key);
    } catch (_) {
      // ignore
    }
  }
}
