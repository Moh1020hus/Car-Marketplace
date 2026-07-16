import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:google_sign_in/google_sign_in.dart';

import '../api/api_client.dart';
import '../models/dealer.dart';

const String googleWebClientId = String.fromEnvironment(
  'GOOGLE_WEB_CLIENT_ID',
  defaultValue:
      '54684241304-jih8cmbokv0errbdcd1t9ifshdk77c9k.apps.googleusercontent.com',
);
const String googleIosClientId = String.fromEnvironment('GOOGLE_IOS_CLIENT_ID');

class AuthService {
  AuthService._();

  static final AuthService instance = AuthService._();

  final _profileController = StreamController<Dealer?>.broadcast();
  Dealer? _currentDealer;

  late final GoogleSignIn _googleSignIn = GoogleSignIn(
    scopes: const ['email', 'profile'],
    serverClientId: kIsWeb ? null : googleWebClientId,
    clientId: kIsWeb
        ? googleWebClientId
        : defaultTargetPlatform == TargetPlatform.iOS &&
                googleIosClientId.isNotEmpty
            ? googleIosClientId
            : null,
  );

  Stream<GoogleSignInAccount?> get googleAccountChanges =>
      _googleSignIn.onCurrentUserChanged;
  Stream<Dealer?> get profileChanges => _profileController.stream;
  Dealer? get currentDealer => _currentDealer;

  Future<Dealer?> signInWithGoogle() async {
    final account = await _googleSignIn.signIn();
    if (account == null) return null;

    return exchangeGoogleAccount(account);
  }

  Future<Dealer> exchangeGoogleAccount(GoogleSignInAccount account) async {
    try {
      final authentication = await account.authentication;
      final idToken = authentication.idToken;
      if (idToken == null || idToken.isEmpty) {
        throw StateError('لم تُرجع Google رمز تسجيل الدخول.');
      }

      final response = await ApiClient.instance.post(
        '/api/auth/google',
        body: {'idToken': idToken},
      ) as Map<String, dynamic>;
      final dealer =
          Dealer.fromJson(response['dealer'] as Map<String, dynamic>);
      await ApiClient.instance.saveTokens(
        response['token'] as String,
        response['refreshToken'] as String?,
      );
      _setCurrentDealer(dealer);
      return dealer;
    } catch (_) {
      await _signOutGoogle();
      rethrow;
    }
  }

  Future<void> signOut() async {
    await ApiClient.instance.logoutSession();
    await ApiClient.instance.clearToken();
    _setCurrentDealer(null);
    await _signOutGoogle();
  }

  /// Permanently deletes the authenticated account after fresh re-authentication.
  ///
  /// Local accounts pass their [password]; Google-only accounts pass null and a
  /// fresh Google ID token is obtained here to prove ownership.
  Future<void> deleteAccount({String? password}) async {
    String? googleIdToken;
    if (password == null) {
      final account = await _googleSignIn.signIn();
      if (account == null) {
        throw StateError('تم إلغاء تأكيد Google.');
      }
      final authentication = await account.authentication;
      googleIdToken = authentication.idToken;
      if (googleIdToken == null || googleIdToken.isEmpty) {
        throw StateError('لم تُرجع Google رمز تأكيد الهوية.');
      }
    }

    await ApiClient.instance.delete(
      '/api/dealers/me',
      body: {
        if (password != null) 'password': password,
        if (googleIdToken != null) 'googleIdToken': googleIdToken,
      },
      // A wrong-password 401 is a re-auth failure, not an expired session;
      // keep the user signed in so they can retry.
      clearTokenOnUnauthorized: false,
    );

    await ApiClient.instance.clearToken();
    _setCurrentDealer(null);
    await _signOutGoogle();
  }

  Future<Dealer?> refreshProfile() async {
    if (!await ApiClient.instance.isLoggedIn) {
      _setCurrentDealer(null);
      return null;
    }
    final response = await ApiClient.instance.get('/api/dealers/me');
    final dealer = Dealer.fromJson(response as Map<String, dynamic>);
    _setCurrentDealer(dealer);
    return dealer;
  }

  Future<Dealer> updateProfile({
    required String phone,
    required String city,
  }) async {
    final response = await ApiClient.instance.put(
      '/api/dealers/me',
      body: {'phone': phone, 'city': city},
    );
    final dealer = Dealer.fromJson(response as Map<String, dynamic>);
    _setCurrentDealer(dealer);
    return dealer;
  }

  void _setCurrentDealer(Dealer? dealer) {
    _currentDealer = dealer;
    _profileController.add(dealer);
  }

  Future<void> _signOutGoogle() async {
    try {
      await _googleSignIn.signOut();
    } catch (_) {
      return;
    }
  }
}
