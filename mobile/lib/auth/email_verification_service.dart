import '../api/api_client.dart';
import 'auth_service.dart';

class EmailVerificationService {
  EmailVerificationService({
    ApiClient? apiClient,
    Future<void> Function()? refreshProfile,
  })  : _apiClient = apiClient ?? ApiClient.instance,
        _refreshProfile = refreshProfile ??
            (() async {
              await AuthService.instance.refreshProfile();
            });

  static final EmailVerificationService instance = EmailVerificationService();

  final ApiClient _apiClient;
  final Future<void> Function() _refreshProfile;

  Future<void> requestCode(String email) async {
    await _apiClient.post(
      '/api/auth/email-verification/request',
      body: {'email': email},
    );
  }

  Future<void> confirmCode({
    required String email,
    required String code,
  }) async {
    final response = await _apiClient.post(
      '/api/auth/email-verification/confirm',
      body: {
        'email': email,
        'code': code,
      },
    ) as Map<String, dynamic>;
    await _apiClient.saveTokens(
      response['token'] as String,
      response['refreshToken'] as String?,
    );
    await _refreshProfile();
  }
}
