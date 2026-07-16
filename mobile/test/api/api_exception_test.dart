import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/api/api_exception.dart';

void main() {
  test('parses field errors and falls back to response request ID header', () {
    final exception = ApiException.fromResponse(
      statusCode: 400,
      body: '''
        {
          "code": "VALIDATION_FAILED",
          "message": "Request validation failed",
          "fieldErrors": {"email": "must be valid"}
        }
      ''',
      headers: {'x-request-id': 'header-request-id'},
    );

    expect(exception.code, 'VALIDATION_FAILED');
    expect(exception.fieldErrors, {'email': 'must be valid'});
    expect(exception.requestId, 'header-request-id');
  });

  test('handles a non-JSON error body safely', () {
    final exception = ApiException.fromResponse(
      statusCode: 502,
      body: '<html>Bad gateway</html>',
      headers: const {},
    );

    expect(exception.code, 'HTTP_502');
    expect(exception.statusCode, 502);
    expect(exception.fieldErrors, isEmpty);
  });
}
