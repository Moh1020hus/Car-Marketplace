import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/auth/password_service.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  test('requests a reset code and confirms the new password', () async {
    final requests = <http.Request>[];
    final apiClient = ApiClient(
      httpClient: MockClient((request) async {
        requests.add(request);
        return http.Response('', 204);
      }),
    );
    final service = PasswordService(apiClient: apiClient);

    await service.requestReset('dealer@example.com');
    await service.resetPassword(
      email: 'dealer@example.com',
      code: '123456',
      newPassword: 'new-password-1',
    );

    expect(
      requests.map((request) => request.url.path),
      [
        '/api/auth/password/forgot',
        '/api/auth/password/reset',
      ],
    );
    expect(
      jsonDecode(requests.first.body),
      {'email': 'dealer@example.com'},
    );
    expect(
      jsonDecode(requests.last.body),
      {
        'email': 'dealer@example.com',
        'code': '123456',
        'newPassword': 'new-password-1',
      },
    );
  });

  test('changes a local password with the current password', () async {
    late http.Request captured;
    final apiClient = ApiClient(
      httpClient: MockClient((request) async {
        captured = request;
        return http.Response('', 204);
      }),
    );
    final service = PasswordService(apiClient: apiClient);
    await apiClient.saveTokens('dealer-token', null);

    await service.changePassword(
      currentPassword: 'old-password',
      newPassword: 'new-password-2',
    );

    expect(captured.method, 'PUT');
    expect(captured.url.path, '/api/dealers/me/password');
    expect(captured.headers['Authorization'], 'Bearer dealer-token');
    expect(
      jsonDecode(captured.body),
      {
        'currentPassword': 'old-password',
        'newPassword': 'new-password-2',
      },
    );
  });

  test('omits the current password when setting a first password', () async {
    late http.Request captured;
    final apiClient = ApiClient(
      httpClient: MockClient((request) async {
        captured = request;
        return http.Response('', 204);
      }),
    );
    final service = PasswordService(apiClient: apiClient);

    await service.changePassword(newPassword: 'first-password-1');

    expect(
      jsonDecode(captured.body),
      {'newPassword': 'first-password-1'},
    );
  });

  test('wrong current password does not clear the valid session', () async {
    final apiClient = ApiClient(
      httpClient: MockClient((request) async {
        return http.Response(
          jsonEncode({
            'code': 'UNAUTHORIZED',
            'message': 'Current password is incorrect',
            'fieldErrors': <String, String>{},
          }),
          401,
          headers: {'content-type': 'application/json'},
        );
      }),
    );
    final service = PasswordService(apiClient: apiClient);
    await apiClient.saveTokens('still-valid-token', null);

    await expectLater(
      service.changePassword(
        currentPassword: 'wrong-password',
        newPassword: 'new-password-3',
      ),
      throwsA(isA<ApiException>()),
    );

    expect(await apiClient.token, 'still-valid-token');
  });
}
