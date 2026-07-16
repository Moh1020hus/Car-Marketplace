import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() async {
    FlutterSecureStorage.setMockInitialValues({});
    await ApiClient.instance.clearToken();
  });

  test('broadcasts login and logout changes', () async {
    final events = ApiClient.instance.authStateChanges.take(2).toList();

    await ApiClient.instance.saveTokens('test-token', 'test-refresh');
    await ApiClient.instance.clearToken();

    expect(await events, [true, false]);
  });

  test('adds authorization and request ID headers', () async {
    late http.Request captured;
    final client = ApiClient(
      httpClient: MockClient((request) async {
        captured = request;
        return http.Response('{}', 200);
      }),
    );
    await client.saveTokens('opaque-token', null);

    await client.get('/api/dealers/me');

    expect(captured.headers['Authorization'], 'Bearer opaque-token');
    expect(captured.headers['X-Request-Id'], startsWith('mobile-'));
  });

  test('refreshes the session once and retries the failed request', () async {
    final requestedPaths = <String>[];
    final client = ApiClient(
      httpClient: MockClient((request) async {
        requestedPaths.add(request.url.path);
        if (request.url.path == '/api/auth/refresh') {
          expect(jsonDecode(request.body)['refreshToken'], 'refresh-1');
          return http.Response(
            jsonEncode({'token': 'token-2', 'refreshToken': 'refresh-2'}),
            200,
          );
        }
        final authorization = request.headers['Authorization'];
        if (authorization == 'Bearer token-2') {
          return http.Response('{"id": 7}', 200);
        }
        return http.Response('', 401);
      }),
    );
    await client.saveTokens('token-1', 'refresh-1');

    final body = await client.get('/api/dealers/me');

    expect(body, {'id': 7});
    expect(requestedPaths,
        ['/api/dealers/me', '/api/auth/refresh', '/api/dealers/me']);
    expect(await client.token, 'token-2');
    expect(await client.refreshToken, 'refresh-2');
  });

  test('clears the session when refresh is rejected', () async {
    final client = ApiClient(
      httpClient: MockClient((request) async {
        return http.Response('', 401);
      }),
    );
    await client.saveTokens('token-1', 'refresh-1');

    await expectLater(
      client.get('/api/dealers/me'),
      throwsA(isA<ApiException>()),
    );
    expect(await client.isLoggedIn, isFalse);
  });

  test('parses the standardized rate-limit response', () async {
    final client = ApiClient(
      httpClient: MockClient((request) async {
        return http.Response(
          jsonEncode({
            'code': 'RATE_LIMITED',
            'message': 'Too many requests',
            'fieldErrors': <String, String>{},
            'path': '/api/auth/login',
            'requestId': 'request-123',
          }),
          429,
          headers: {
            'Retry-After': '17',
            'X-Request-Id': 'request-123',
          },
        );
      }),
    );

    await expectLater(
      client.post('/api/auth/login', body: const {}),
      throwsA(
        isA<ApiException>()
            .having((e) => e.code, 'code', 'RATE_LIMITED')
            .having((e) => e.requestId, 'requestId', 'request-123')
            .having(
                (e) => e.retryAfter, 'retryAfter', const Duration(seconds: 17)),
      ),
    );
  });

  test('decodes the stable page contract', () async {
    final client = ApiClient(
      httpClient: MockClient((request) async {
        return http.Response(
          jsonEncode({
            'content': [
              {'id': 7}
            ],
            'number': 1,
            'size': 1,
            'totalElements': 3,
            'totalPages': 3,
            'first': false,
            'last': false,
            'empty': false,
          }),
          200,
        );
      }),
    );

    final page = await client.getPage<int>(
      '/api/listings',
      decodeItem: (item) =>
          ((item as Map<String, dynamic>)['id'] as num).toInt(),
    );

    expect(page.content, [7]);
    expect(page.number, 1);
    expect(page.totalElements, 3);
    expect(page.hasNext, isTrue);
  });

  test('uploads image bytes as multipart data', () async {
    late http.Request captured;
    final client = ApiClient(
      httpClient: MockClient((request) async {
        captured = request;
        return http.Response('{"id":1,"url":"image.jpg"}', 201);
      }),
    );

    await client.uploadBytes(
      '/api/listings/1/images',
      fieldName: 'file',
      bytes: [1, 2, 3, 4],
      fileName: 'car.webp',
      contentType: 'image/webp',
    );

    expect(captured.method, 'POST');
    expect(captured.headers['content-type'], contains('multipart/form-data'));
    expect(captured.bodyBytes, containsAllInOrder([1, 2, 3, 4]));
  });
}
