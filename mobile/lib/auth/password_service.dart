import '../api/api_client.dart';

class PasswordService {
  PasswordService({ApiClient? apiClient})
      : _apiClient = apiClient ?? ApiClient.instance;

  static final PasswordService instance = PasswordService();

  final ApiClient _apiClient;

  Future<void> requestReset(String email) async {
    await _apiClient.post(
      '/api/auth/password/forgot',
      body: {'email': email},
    );
  }

  Future<void> resetPassword({
    required String email,
    required String code,
    required String newPassword,
  }) async {
    await _apiClient.post(
      '/api/auth/password/reset',
      body: {
        'email': email,
        'code': code,
        'newPassword': newPassword,
      },
    );
  }

  Future<void> changePassword({
    String? currentPassword,
    required String newPassword,
  }) async {
    await _apiClient.put(
      '/api/dealers/me/password',
      body: {
        if (currentPassword != null) 'currentPassword': currentPassword,
        'newPassword': newPassword,
      },
      clearTokenOnUnauthorized: false,
    );
  }
}
