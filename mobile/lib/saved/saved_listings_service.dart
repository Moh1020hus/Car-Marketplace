import 'dart:async';

import '../api/api_client.dart';

class SavedListingsService {
  SavedListingsService({ApiClient? apiClient})
      : _apiClient = apiClient ?? ApiClient.instance;

  static final SavedListingsService instance = SavedListingsService();

  final ApiClient _apiClient;
  final StreamController<int> _changes = StreamController<int>.broadcast();

  Stream<int> get changes => _changes.stream;

  Future<void> save(int listingId) async {
    await _apiClient.post('/api/saved-listings/$listingId');
    _changes.add(listingId);
  }

  Future<void> unsave(int listingId) async {
    await _apiClient.delete('/api/saved-listings/$listingId');
    _changes.add(listingId);
  }

  void dispose() {
    _changes.close();
  }
}
