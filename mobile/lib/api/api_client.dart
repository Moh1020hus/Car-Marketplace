import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:http/http.dart' as http;
import 'package:http_parser/http_parser.dart';

// Android emulator's alias for the host machine's localhost.
// iOS Simulator can use 'localhost' directly instead.
const String apiBaseUrl = 'http://10.0.2.2:8080';

// The backend returns absolute media URLs pointing at localhost, which
// resolves to the emulator itself rather than the host machine.
String resolveMediaUrl(String url) =>
    url.replaceFirst('localhost', '10.0.2.2').replaceFirst('127.0.0.1', '10.0.2.2');

class ApiException implements Exception {
  final int statusCode;
  final String message;

  ApiException(this.statusCode, this.message);

  @override
  String toString() => message;
}

class ApiClient {
  ApiClient._();
  static final ApiClient instance = ApiClient._();

  final _storage = const FlutterSecureStorage();
  static const _tokenKey = 'auth_token';

  String? _cachedToken;
  int? _cachedDealerId;

  Future<String?> get token async {
    return _cachedToken ??= await _storage.read(key: _tokenKey);
  }

  Future<int?> get dealerId async {
    if (_cachedDealerId != null) return _cachedDealerId;
    final t = await token;
    if (t == null) return null;
    _cachedDealerId = _decodeDealerId(t);
    return _cachedDealerId;
  }

  Future<bool> get isLoggedIn async => (await token) != null;

  Future<void> saveToken(String token) async {
    _cachedToken = token;
    _cachedDealerId = _decodeDealerId(token);
    await _storage.write(key: _tokenKey, value: token);
  }

  Future<void> clearToken() async {
    _cachedToken = null;
    _cachedDealerId = null;
    await _storage.delete(key: _tokenKey);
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
    final t = await token;
    return {
      if (json) 'Content-Type': 'application/json',
      if (t != null) 'Authorization': 'Bearer $t',
    };
  }

  Uri _uri(String path, [Map<String, dynamic>? query]) {
    final entries = (query ?? const {}).entries.where((e) => e.value != null);
    final cleanQuery = {for (final e in entries) e.key: e.value.toString()};
    return Uri.parse('$apiBaseUrl$path')
        .replace(queryParameters: cleanQuery.isEmpty ? null : cleanQuery);
  }

  Future<dynamic> get(String path, {Map<String, dynamic>? query}) async {
    final response = await http.get(_uri(path, query), headers: await _headers());
    return _handle(response);
  }

  Future<dynamic> post(String path, {Object? body}) async {
    final response = await http.post(
      _uri(path),
      headers: await _headers(json: true),
      body: body == null ? null : jsonEncode(body),
    );
    return _handle(response);
  }

  Future<dynamic> uploadFile(
    String path, {
    required String fieldName,
    required String filePath,
    String contentType = 'image/jpeg',
  }) async {
    final request = http.MultipartRequest('POST', _uri(path));
    request.headers.addAll(await _headers());
    request.files.add(await http.MultipartFile.fromPath(
      fieldName,
      filePath,
      contentType: MediaType.parse(contentType),
    ));
    final streamed = await request.send();
    final response = await http.Response.fromStream(streamed);
    return _handle(response);
  }

  Future<dynamic> put(String path, {Object? body}) async {
    final response = await http.put(
      _uri(path),
      headers: await _headers(json: true),
      body: body == null ? null : jsonEncode(body),
    );
    return _handle(response);
  }

  Future<dynamic> delete(String path) async {
    final response = await http.delete(_uri(path), headers: await _headers());
    return _handle(response);
  }

  dynamic _handle(http.Response response) {
    if (response.statusCode >= 200 && response.statusCode < 300) {
      if (response.body.isEmpty) return null;
      return jsonDecode(response.body);
    }
    String message = 'Request failed (${response.statusCode})';
    try {
      final decoded = jsonDecode(response.body);
      if (decoded is Map && decoded['message'] != null) {
        message = decoded['message'].toString();
      }
    } catch (_) {
      // Response body wasn't JSON; fall back to the generic message above.
    }
    throw ApiException(response.statusCode, message);
  }
}
