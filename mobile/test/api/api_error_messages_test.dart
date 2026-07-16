import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/api/api_exception.dart';
import 'package:souq_sayarat/l10n/api_error_messages.dart';

void main() {
  test('shows retry timing and request reference for rate limits', () {
    const exception = ApiException(
      statusCode: 429,
      code: 'RATE_LIMITED',
      message: 'Too many requests',
      requestId: 'request-9',
      retryAfter: Duration(seconds: 9),
    );

    final message = localizedApiErrorWithReference(exception);

    expect(message, contains('9'));
    expect(message, contains('request-9'));
  });

  test('turns backend field validation into an Arabic field message', () {
    const exception = ApiException(
      statusCode: 400,
      code: 'VALIDATION_FAILED',
      message: 'Request validation failed',
      fieldErrors: {'email': 'must be valid'},
    );

    expect(localizedApiError(exception), contains('البريد الإلكتروني'));
  });
}
