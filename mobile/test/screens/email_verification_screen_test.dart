import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/auth/email_verification_service.dart';
import 'package:souq_sayarat/screens/auth/email_verification_screen.dart';

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('auto-requests a code and confirms the email', (tester) async {
    final requests = <http.Request>[];
    final service = EmailVerificationService(
      apiClient: ApiClient(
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
      ),
      refreshProfile: () async {},
    );

    await tester.pumpWidget(
      MaterialApp(
        home: Builder(
          builder: (context) => TextButton(
            key: const Key('openVerification'),
            onPressed: () {
              Navigator.of(context).push(
                MaterialPageRoute<void>(
                  builder: (_) => EmailVerificationScreen(
                    email: 'dealer@example.com',
                    autoRequestCode: true,
                    verificationService: service,
                  ),
                ),
              );
            },
            child: const Text('Open'),
          ),
        ),
      ),
    );

    await tester.tap(find.byKey(const Key('openVerification')));
    await tester.pumpAndSettle();

    expect(requests.first.url.path, '/api/auth/email-verification/request');
    await tester.enterText(
      find.byKey(const Key('emailVerificationCode')),
      '123456',
    );
    await tester.tap(find.byKey(const Key('confirmEmailVerification')));
    await tester.pumpAndSettle();

    expect(requests.last.url.path, '/api/auth/email-verification/confirm');
    expect(find.byKey(const Key('openVerification')), findsOneWidget);
  });
}
