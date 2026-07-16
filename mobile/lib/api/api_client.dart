import 'dart:async';
import 'dart:convert';
import 'dart:math';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:http/http.dart' as http;
import 'package:http_parser/http_parser.dart';

import 'api_exception.dart';
import 'api_page.dart';

export 'api_exception.dart';
export 'api_page.dart';

const String apiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8080',
);

final String _apiHost = Uri.parse(apiBaseUrl).host;

String resolveMediaUrl(String url) =>
    url.replaceFirst('localhost', _apiHost).replaceFirst('127.0.0.1', _apiHost);

class ApiClient {
  ApiClient({
    http.Client? httpClient,
    FlutterSecureStorage? storage,
  })  : _httpClient = httpClient ?? http.Client(),
        _storage = storage ?? const FlutterSecureStorage();

  /// Process-wide client. Reassignable so widget tests can install an
  /// [ApiClient] backed by a mock [http.Client].
  static ApiClient instance = ApiClient();

  static const _tokenKey = 'auth_token';
  static const _refreshTokenKey = 'refresh_token';
  static const _requestTimeout = Duration(seconds: 20);

  final http.Client _httpClient;
  final FlutterSecureStorage _storage;
  final _authStateController = StreamController<bool>.broadcast();
  final Random _random = Random.secure();

  String? _cachedToken;
  String? _cachedRefreshToken;
  int? _cachedDealerId;
  Future<bool>? _refreshInFlight;

  Future<String?> get token async {
    return _cachedToken ??= await _storage.read(key: _tokenKey);
  }

  Future<String?> get refreshToken async {
    return _cachedRefreshToken ??= await _storage.read(key: _refreshTokenKey);
  }

  Future<int?> get dealerId async {
    if (_cachedDealerId != null) return _cachedDealerId;
    final currentToken = await token;
    if (currentToken == null) return null;
    _cachedDealerId = _decodeDealerId(currentToken);
    return _cachedDealerId;
  }

  Future<bool> get isLoggedIn async => (await token) != null;
  Stream<bool> get authStateChanges => _authStateController.stream;

  /// Stores a freshly issued token pair; sessions always carry both tokens.
  Future<void> saveTokens(String token, String? refreshToken) async {
    _cachedToken = token;
    _cachedDealerId = _decodeDealerId(token);
    await _storage.write(key: _tokenKey, value: token);
    if (refreshToken != null) {
      _cachedRefreshToken = refreshToken;
      await _storage.write(key: _refreshTokenKey, value: refreshToken);
    }
    _authStateController.add(true);
  }

  Future<void> clearToken() async {
    _cachedToken = null;
    _cachedRefreshToken = null;
    _cachedDealerId = null;
    await _storage.delete(key: _tokenKey);
    await _storage.delete(key: _refreshTokenKey);
    _authStateController.add(false);
  }

  int? _decodeDealerId(String jwt) {
    try {
      final payload = jwt.split('.')[1];
      final normalized = base64Url.normalize(payload);
      final decoded = jsonDecode(utf8.decode(base64Url.decode(normalized)));
      return int.parse(decoded['sub'].toString());
    } catch (_) {
      return null;
    }
  }

  Future<Map<String, String>> _headers({bool json = false}) async {
    final currentToken = await token;
    return {
      if (json) 'Content-Type': 'application/json',
      if (currentToken != null) 'Authorization': 'Bearer $currentToken',
      'X-Request-Id': _newRequestId(),
    };
  }

  String _newRequestId() {
    final timestamp = DateTime.now().microsecondsSinceEpoch;
    final suffix = _random.nextInt(0x7fffffff).toRadixString(16);
    return 'mobile-$timestamp-$suffix';
  }

  Uri _uri(String path, [Map<String, dynamic>? query]) {
    final entries = (query ?? const {}).entries.where((e) => e.value != null);
    final cleanQuery = {for (final e in entries) e.key: e.value.toString()};
    return Uri.parse('$apiBaseUrl$path')
        .replace(queryParameters: cleanQuery.isEmpty ? null : cleanQuery);
  }

  Future<dynamic> get(String path, {Map<String, dynamic>? query}) {
    return _send(() async => _httpClient
        .get(_uri(path, query), headers: await _headers())
        .timeout(_requestTimeout));
  }

  Future<ApiPage<T>> getPage<T>(
    String path, {
    Map<String, dynamic>? query,
    required T Function(Object? json) decodeItem,
  }) async {
    final body = await get(path, query: query);
    if (body is! Map<String, dynamic>) {
      throw const FormatException('Expected a paginated API response');
    }
    return ApiPage.fromJson(body, decodeItem);
  }

  Future<dynamic> post(String path, {Object? body}) {
    return _send(() async => _httpClient
        .post(
          _uri(path),
          headers: await _headers(json: true),
          body: body == null ? null : jsonEncode(body),
        )
        .timeout(_requestTimeout));
  }

  Future<dynamic> uploadBytes(
    String path, {
    required String fieldName,
    required List<int> bytes,
    required String fileName,
    String contentType = 'image/jpeg',
  }) {
    return _send(() async {
      final request = http.MultipartRequest('POST', _uri(path));
      request.headers.addAll(await _headers());
      request.files.add(http.MultipartFile.fromBytes(
        fieldName,
        bytes,
        filename: fileName,
        contentType: MediaType.parse(contentType),
      ));
      final streamed =
          await _httpClient.send(request).timeout(const Duration(seconds: 60));
      return http.Response.fromStream(streamed);
    });
  }

  Future<dynamic> put(
    String path, {
    Object? body,
    bool clearTokenOnUnauthorized = true,
  }) {
    return _send(
      () async => _httpClient
          .put(
            _uri(path),
            headers: await _headers(json: true),
            body: body == null ? null : jsonEncode(body),
          )
          .timeout(_requestTimeout),
      clearTokenOnUnauthorized: clearTokenOnUnauthorized,
    );
  }

  Future<dynamic> delete(
    String path, {
    Object? body,
    bool clearTokenOnUnauthorized = true,
  }) {
    return _send(
      () async => _httpClient
          .delete(
            _uri(path),
            headers: await _headers(json: body != null),
            body: body == null ? null : jsonEncode(body),
          )
          .timeout(_requestTimeout),
      clearTokenOnUnauthorized: clearTokenOnUnauthorized,
    );
  }

  /// Executes a request and retries it once after a successful token refresh.
  ///
  /// The request closure rebuilds headers on every attempt so the retry picks
  /// up the rotated access token.
  Future<dynamic> _send(
    Future<http.Response> Function() request, {
    bool clearTokenOnUnauthorized = true,
  }) async {
    var response = await request();
    if (response.statusCode == 401 && await _tryRefresh()) {
      response = await request();
    }
    return _handle(response, clearTokenOnUnauthorized: clearTokenOnUnauthorized);
  }

  /// Rotates the session once for concurrent callers; false when impossible.
  Future<bool> _tryRefresh() async {
    final raw = await refreshToken;
    if (raw == null) return false;
    final pending = _refreshInFlight ??=
        _refreshSession(raw).whenComplete(() => _refreshInFlight = null);
    return pending;
  }

  /// Exchanges the stored refresh token for a new pair via the public endpoint.
  Future<bool> _refreshSession(String rawRefreshToken) async {
    try {
      final response = await _httpClient
          .post(
            _uri('/api/auth/refresh'),
            headers: {
              'Content-Type': 'application/json',
              'X-Request-Id': _newRequestId(),
            },
            body: jsonEncode({'refreshToken': rawRefreshToken}),
          )
          .timeout(_requestTimeout);
      if (response.statusCode != 200) return false;
      final body = jsonDecode(response.body) as Map<String, dynamic>;
      await saveTokens(
        body['token'] as String,
        body['refreshToken'] as String?,
      );
      return true;
    } catch (_) {
      return false;
    }
  }

  /// Revokes the current session on the server; safe to call when offline.
  Future<void> logoutSession() async {
    final raw = await refreshToken;
    if (raw == null) return;
    try {
      await _httpClient
          .post(
            _uri('/api/auth/logout'),
            headers: await _headers(json: true),
            body: jsonEncode({'refreshToken': raw}),
          )
          .timeout(_requestTimeout);
    } catch (_) {
      // Local sign-out proceeds even when the server is unreachable.
    }
  }

  Future<dynamic> _handle(
    http.Response response, {
    bool clearTokenOnUnauthorized = true,
  }) async {
    if (response.statusCode >= 200 && response.statusCode < 300) {
      if (response.body.isEmpty) return null;
      return jsonDecode(response.body);
    }
    if (response.statusCode == 401 &&
        clearTokenOnUnauthorized &&
        await isLoggedIn) {
      await clearToken();
    }
    throw ApiException.fromResponse(
      statusCode: response.statusCode,
      body: response.body,
      headers: response.headers,
    );
  }
}
