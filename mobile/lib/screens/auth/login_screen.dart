import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:google_sign_in/google_sign_in.dart';

import '../../api/api_client.dart';
import '../../auth/auth_service.dart';
import '../../auth/google_sign_in_button_stub.dart'
    if (dart.library.html) '../../auth/google_sign_in_button_web.dart';
import '../../l10n/api_error_messages.dart';
import '../../models/dealer.dart';
import 'complete_profile_screen.dart';
import 'email_verification_screen.dart';
import 'forgot_password_screen.dart';
import 'register_screen.dart';

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key});

  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final _formKey = GlobalKey<FormState>();
  final _emailController = TextEditingController();
  final _passwordController = TextEditingController();
  StreamSubscription<GoogleSignInAccount?>? _googleAccountSubscription;
  bool _busy = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    if (kIsWeb) {
      _googleAccountSubscription =
          AuthService.instance.googleAccountChanges.listen(
        (account) {
          if (account != null) {
            unawaited(_handleGoogleWebAccount(account));
          }
        },
        onError: _showGoogleError,
      );
    }
  }

  @override
  void dispose() {
    _googleAccountSubscription?.cancel();
    _emailController.dispose();
    _passwordController.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final body = await ApiClient.instance.post('/api/auth/login', body: {
        'email': _emailController.text.trim(),
        'password': _passwordController.text,
      }) as Map<String, dynamic>;
      await ApiClient.instance.saveTokens(
        body['token'] as String,
        body['refreshToken'] as String?,
      );
      await AuthService.instance.refreshProfile();
      if (mounted) Navigator.of(context).pop(true);
    } catch (error) {
      if (!mounted) return;
      if (error is ApiException && error.code == 'EMAIL_NOT_VERIFIED') {
        final verified = await Navigator.of(context).push<bool>(
          MaterialPageRoute(
            builder: (_) => EmailVerificationScreen(
              email: _emailController.text.trim(),
              autoRequestCode: true,
            ),
          ),
        );
        if (verified == true && mounted) Navigator.of(context).pop(true);
        return;
      }
      setState(() => _error = localizedApiErrorWithReference(error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _forgotPassword() async {
    final changed = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => ForgotPasswordScreen(
          initialEmail: _emailController.text,
        ),
      ),
    );
    if (changed == true && mounted) {
      _passwordController.clear();
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text(
            'تم تغيير كلمة المرور. يمكنك تسجيل الدخول الآن.',
          ),
        ),
      );
    }
  }

  Future<void> _signInWithGoogle() async {
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final dealer = await AuthService.instance.signInWithGoogle();
      if (!mounted || dealer == null) return;
      await _completeGoogleSignIn(dealer);
    } catch (error) {
      _showGoogleError(error);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _handleGoogleWebAccount(GoogleSignInAccount account) async {
    if (_busy) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final dealer = await AuthService.instance.exchangeGoogleAccount(account);
      if (mounted) await _completeGoogleSignIn(dealer);
    } catch (error) {
      _showGoogleError(error);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _completeGoogleSignIn(Dealer dealer) async {
    if (dealer.needsProfileCompletion) {
      final completed = await Navigator.of(context).push<bool>(
        MaterialPageRoute(
          builder: (_) => CompleteProfileScreen(dealer: dealer),
        ),
      );
      if (completed != true) {
        await AuthService.instance.signOut();
        return;
      }
    }

    if (mounted) Navigator.of(context).pop(true);
  }

  void _showGoogleError(Object error) {
    if (!mounted) return;
    if (error is ApiException && error.statusCode == 409) {
      setState(() {
        _error =
            'هذا البريد مرتبط مسبقاً بحساب يستخدم كلمة مرور. سجّل الدخول بكلمة المرور.';
      });
    } else {
      setState(() => _error = localizedApiErrorWithReference(error));
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('تسجيل الدخول')),
      body: SafeArea(
        child: Align(
          alignment: Alignment.topCenter,
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 520),
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Form(
                key: _formKey,
                child: ListView(
                  children: [
                    const SizedBox(height: 16),
                    Text('مرحباً بعودتك',
                        style: Theme.of(context).textTheme.headlineSmall),
                    const SizedBox(height: 24),
                    TextFormField(
                      controller: _emailController,
                      keyboardType: TextInputType.emailAddress,
                      decoration:
                          const InputDecoration(labelText: 'البريد الإلكتروني'),
                      validator: (v) =>
                          (v == null || v.isEmpty) ? 'مطلوب' : null,
                    ),
                    const SizedBox(height: 12),
                    TextFormField(
                      controller: _passwordController,
                      obscureText: true,
                      decoration:
                          const InputDecoration(labelText: 'كلمة المرور'),
                      validator: (v) =>
                          (v == null || v.isEmpty) ? 'مطلوب' : null,
                    ),
                    Align(
                      alignment: AlignmentDirectional.centerEnd,
                      child: TextButton(
                        key: const Key('forgotPassword'),
                        onPressed: _busy ? null : _forgotPassword,
                        child: const Text('نسيت كلمة المرور؟'),
                      ),
                    ),
                    if (_error != null) ...[
                      const SizedBox(height: 12),
                      Text(_error!,
                          style: TextStyle(
                              color: Theme.of(context).colorScheme.error)),
                    ],
                    const SizedBox(height: 20),
                    FilledButton(
                      onPressed: _busy ? null : _submit,
                      child: _busy
                          ? const SizedBox(
                              width: 20,
                              height: 20,
                              child: CircularProgressIndicator(strokeWidth: 2))
                          : const Text('تسجيل الدخول'),
                    ),
                    const SizedBox(height: 16),
                    const Row(
                      children: [
                        Expanded(child: Divider()),
                        Padding(
                          padding: EdgeInsets.symmetric(horizontal: 12),
                          child: Text('أو'),
                        ),
                        Expanded(child: Divider()),
                      ],
                    ),
                    const SizedBox(height: 16),
                    if (kIsWeb)
                      LayoutBuilder(
                        builder: (context, constraints) {
                          final buttonWidth =
                              constraints.maxWidth.clamp(200.0, 400.0);
                          final platformViewOffset =
                              -(MediaQuery.sizeOf(context).width - buttonWidth);
                          return Directionality(
                            // Google localizes its platform view through locale: ar.
                            textDirection: TextDirection.ltr,
                            child: SizedBox(
                              width: double.infinity,
                              height: 44,
                              child: Center(
                                child: IgnorePointer(
                                  ignoring: _busy,
                                  child: SizedBox(
                                    width: buttonWidth,
                                    height: 44,
                                    child: Stack(
                                      children: [
                                        Positioned.fill(
                                          child: Transform.translate(
                                            // Keep Flutter's RTL platform view centered.
                                            offset:
                                                Offset(platformViewOffset, 0),
                                            child: buildGoogleSignInButton(
                                              width: buttonWidth,
                                            ),
                                          ),
                                        ),
                                        const Positioned(
                                          left: 1,
                                          right: 48,
                                          top: 1,
                                          bottom: 1,
                                          child: IgnorePointer(
                                            child: Directionality(
                                              textDirection: TextDirection.rtl,
                                              child: DecoratedBox(
                                                decoration: BoxDecoration(
                                                  color: Color(0xFFFFFFFF),
                                                  borderRadius:
                                                      BorderRadius.horizontal(
                                                    left: Radius.circular(3),
                                                  ),
                                                ),
                                                child: Center(
                                                  child: Text(
                                                    'المتابعة باستخدام Google',
                                                    style: TextStyle(
                                                      color: Color(0xFF202124),
                                                      fontWeight:
                                                          FontWeight.w500,
                                                    ),
                                                  ),
                                                ),
                                              ),
                                            ),
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                ),
                              ),
                            ),
                          );
                        },
                      )
                    else
                      OutlinedButton.icon(
                        onPressed: _busy ? null : _signInWithGoogle,
                        icon: const Text(
                          'G',
                          style: TextStyle(fontWeight: FontWeight.bold),
                        ),
                        label: const Text('المتابعة باستخدام Google'),
                      ),
                    const SizedBox(height: 12),
                    TextButton(
                      onPressed: () async {
                        final registered =
                            await Navigator.of(context).push<bool>(
                          MaterialPageRoute(
                              builder: (_) => const RegisterScreen()),
                        );
                        if (registered == true && context.mounted) {
                          Navigator.of(context).pop(true);
                        }
                      },
                      child: const Text('ليس لديك حساب؟ أنشئ حساباً'),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
