import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:souq_sayarat/api/api_client.dart';
import 'package:souq_sayarat/auth/password_service.dart';
import 'package:souq_sayarat/screens/account/change_password_screen.dart';
import 'package:souq_sayarat/screens/auth/forgot_password_screen.dart';

void main() {
  setUp(() {
    FlutterSecureStorage.setMockInitialValues({});
  });

  testWidgets('forgot-password request reveals the code and password form',
      (tester) async {
    late http.Request captured;
    final service = PasswordService(
      apiClient: ApiClient(
        httpClient: MockClient((request) async {
          captured = request;
          return http.Response('', 204);
        }),
      ),
    );

    await tester.pumpWidget(
      MaterialApp(
        home: ForgotPasswordScreen(passwordService: service),
      ),
    );

    await tester.enterText(
      find.byKey(const Key('forgotPasswordEmail')),
      'dealer@example.com',
    );
    await tester.tap(find.byKey(const Key('requestResetCode')));
    await tester.pump();
    await tester.runAsync(
      () => Future<void>.delayed(const Duration(milliseconds: 50)),
    );
    await tester.pump();

    expect(captured.url.path, '/api/auth/password/forgot');
    expect(jsonDecode(captured.body), {'email': 'dealer@example.com'});
    expect(find.byKey(const Key('passwordResetCode')), findsOneWidget);
    expect(find.byKey(const Key('resetNewPassword')), findsOneWidget);
  });

  testWidgets('change-password screen explains a wrong current password',
      (tester) async {
    final service = PasswordService(
      apiClient: ApiClient(
        httpClient: MockClient((request) async {
          return http.Response(
            jsonEncode({
              'code': 'UNAUTHORIZED',
              'message': 'Current password is incorrect',
              'fieldErrors': <String, String>{},
            }),
            401,
          );
        }),
      ),
    );

    await tester.pumpWidget(
      MaterialApp(
        home: ChangePasswordScreen(passwordService: service),
      ),
    );

    await tester.enterText(
      find.byKey(const Key('currentPassword')),
      'wrong-password',
    );
    await tester.enterText(
      find.byKey(const Key('changeNewPassword')),
      'new-password-1',
    );
    await tester.enterText(
      find.byKey(const Key('changeConfirmPassword')),
      'new-password-1',
    );
    final submit = find.byKey(const Key('changePassword'));
    await tester.ensureVisible(submit);
    await tester.tap(submit);
    await tester.pump();
    await tester.runAsync(
      () => Future<void>.delayed(const Duration(milliseconds: 50)),
    );
    await tester.pump();

    expect(find.text('كلمة المرور الحالية غير صحيحة.'), findsOneWidget);
  });
}
