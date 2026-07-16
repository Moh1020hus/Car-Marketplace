import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/saved/saved_listings_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  test('save and unsave notify subscribers after successful mutations',
      () async {
    FlutterSecureStorage.setMockInitialValues({});
    final methods = <String>[];
    final apiClient = ApiClient(
      httpClient: MockClient((request) async {
        methods.add(request.method);
        return http.Response('', 204);
      }),
    );
    final service = SavedListingsService(apiClient: apiClient);
    final events = service.changes.take(2).toList();

    await service.save(42);
    await service.unsave(42);

    expect(methods, ['POST', 'DELETE']);
    expect(await events, [42, 42]);
    service.dispose();
  });
}
