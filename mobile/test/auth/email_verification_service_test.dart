import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/auth/email_verification_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  test('requests a code, confirms it, stores the token, and refreshes profile',
      () async {
    final requests = <http.Request>[];
    var refreshes = 0;
    final apiClient = ApiClient(
      httpClient: MockClient((request) async {
        requests.add(request);
        if (request.url.path.endsWith('/confirm')) {
          return http.Response(
            jsonEncode({'token': 'verified-token'}),
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        return http.Response('', 204);
      }),
    );
    final service = EmailVerificationService(
      apiClient: apiClient,
      refreshProfile: () async {
        refreshes++;
      },
    );

    await service.requestCode('dealer@example.com');
    await service.confirmCode(
      email: 'dealer@example.com',
      code: '123456',
    );

    expect(
      requests.map((request) => request.url.path),
      [
        '/api/auth/email-verification/request',
        '/api/auth/email-verification/confirm',
      ],
    );
    expect(
      jsonDecode(requests.first.body),
      {'email': 'dealer@example.com'},
    );
    expect(
      jsonDecode(requests.last.body),
      {'email': 'dealer@example.com', 'code': '123456'},
    );
    expect(await apiClient.token, 'verified-token');
    expect(refreshes, 1);
  });
}
