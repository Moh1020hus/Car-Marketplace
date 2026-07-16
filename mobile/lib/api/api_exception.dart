import 'dart:convert';

class ApiException implements Exception {
  final int statusCode;
  final String code;
  final String message;
  final Map<String, String> fieldErrors;
  final String? requestId;
  final String? path;
  final Duration? retryAfter;

  const ApiException({
    required this.statusCode,
    required this.code,
    required this.message,
    this.fieldErrors = const {},
    this.requestId,
    this.path,
    this.retryAfter,
  });

  factory ApiException.fromResponse({
    required int statusCode,
    required String body,
    required Map<String, String> headers,
  }) {
    Map<String, dynamic> payload = const {};
    try {
      final decoded = jsonDecode(body);
      if (decoded is Map<String, dynamic>) payload = decoded;
    } catch (_) {
      // Non-JSON failures still become a predictable client exception.
    }

    final rawFields = payload['fieldErrors'];
    final fieldErrors = <String, String>{};
    if (rawFields is Map) {
      for (final entry in rawFields.entries) {
        fieldErrors[entry.key.toString()] = entry.value.toString();
      }
    }

    final retryAfterSeconds = int.tryParse(
      _header(headers, 'retry-after') ?? '',
    );
    final responseRequestId = payload['requestId']?.toString().trim();
    final headerRequestId = _header(headers, 'x-request-id')?.trim();

    return ApiException(
      statusCode: statusCode,
      code: payload['code']?.toString() ?? 'HTTP_$statusCode',
      message: payload['message']?.toString() ?? 'Request failed ($statusCode)',
      fieldErrors: fieldErrors,
      requestId: responseRequestId?.isNotEmpty == true
          ? responseRequestId
          : headerRequestId?.isNotEmpty == true
              ? headerRequestId
              : null,
      path: payload['path']?.toString(),
      retryAfter: retryAfterSeconds == null
          ? null
          : Duration(seconds: retryAfterSeconds),
    );
  }

  static String? _header(Map<String, String> headers, String name) {
    final normalized = name.toLowerCase();
    for (final entry in headers.entries) {
      if (entry.key.toLowerCase() == normalized) return entry.value;
    }
    return null;
  }

  @override
  String toString() => message;
}
