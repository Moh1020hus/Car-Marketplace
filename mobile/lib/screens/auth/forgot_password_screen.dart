import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../auth/password_service.dart';
import '../../l10n/api_error_messages.dart';

class ForgotPasswordScreen extends StatefulWidget {
  const ForgotPasswordScreen({
    super.key,
    this.initialEmail = '',
    this.passwordService,
  });

  final String initialEmail;
  final PasswordService? passwordService;

  @override
  State<ForgotPasswordScreen> createState() => _ForgotPasswordScreenState();
}

class _ForgotPasswordScreenState extends State<ForgotPasswordScreen> {
  final _emailFormKey = GlobalKey<FormState>();
  final _resetFormKey = GlobalKey<FormState>();
  late final TextEditingController _emailController;
  final _codeController = TextEditingController();
  final _newPasswordController = TextEditingController();
  final _confirmPasswordController = TextEditingController();

  bool _codeRequested = false;
  bool _busy = false;
  String? _error;

  PasswordService get _passwordService =>
      widget.passwordService ?? PasswordService.instance;

  @override
  void initState() {
    super.initState();
    _emailController = TextEditingController(text: widget.initialEmail.trim());
  }

  @override
  void dispose() {
    _emailController.dispose();
    _codeController.dispose();
    _newPasswordController.dispose();
    _confirmPasswordController.dispose();
    super.dispose();
  }

  String? _validateEmail(String? value) {
    final email = value?.trim() ?? '';
    if (email.isEmpty) return 'البريد الإلكتروني مطلوب';
    if (!email.contains('@')) return 'أدخل بريداً إلكترونياً صحيحاً';
    return null;
  }

  String? _validateNewPassword(String? value) {
    final length = value?.length ?? 0;
    if (length < 8) return 'أدخل 8 أحرف على الأقل';
    if (length > 72) return 'الحد الأقصى 72 حرفاً';
    return null;
  }

  Future<void> _requestCode({bool resend = false}) async {
    if (!resend && !_emailFormKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await _passwordService.requestReset(_emailController.text.trim());
      if (!mounted) return;
      setState(() => _codeRequested = true);
      if (resend) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('تم طلب رمز تحقق جديد')),
        );
      }
    } catch (error) {
      if (mounted) {
        setState(() => _error = localizedApiErrorWithReference(error));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _resetPassword() async {
    if (!_resetFormKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await _passwordService.resetPassword(
        email: _emailController.text.trim(),
        code: _codeController.text.trim(),
        newPassword: _newPasswordController.text,
      );
      if (mounted) Navigator.of(context).pop(true);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error is ApiException && error.statusCode == 401
            ? 'رمز التحقق غير صحيح أو منتهي الصلاحية.'
            : localizedApiErrorWithReference(error);
      });
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _changeEmail() {
    setState(() {
      _codeRequested = false;
      _error = null;
      _codeController.clear();
      _newPasswordController.clear();
      _confirmPasswordController.clear();
    });
  }

  Widget _errorMessage() {
    if (_error == null) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.only(top: 12),
      child: Text(
        _error!,
        style: TextStyle(color: Theme.of(context).colorScheme.error),
      ),
    );
  }

  Widget _progress() {
    return const SizedBox(
      width: 20,
      height: 20,
      child: CircularProgressIndicator(strokeWidth: 2),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('استعادة كلمة المرور')),
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: _codeRequested ? _buildResetForm() : _buildEmailForm(),
        ),
      ),
    );
  }

  Widget _buildEmailForm() {
    return Form(
      key: _emailFormKey,
      child: ListView(
        children: [
          Text(
            'نسيت كلمة المرور؟',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 12),
          const Text(
            'أدخل بريدك الإلكتروني. إذا كان مرتبطاً بحساب محلي، سنرسل رمز تحقق لإعادة تعيين كلمة المرور.',
          ),
          const SizedBox(height: 24),
          TextFormField(
            key: const Key('forgotPasswordEmail'),
            controller: _emailController,
            keyboardType: TextInputType.emailAddress,
            textInputAction: TextInputAction.done,
            autofillHints: const [AutofillHints.email],
            decoration: const InputDecoration(labelText: 'البريد الإلكتروني'),
            validator: _validateEmail,
            onFieldSubmitted: (_) {
              if (!_busy) _requestCode();
            },
          ),
          _errorMessage(),
          const SizedBox(height: 20),
          FilledButton(
            key: const Key('requestResetCode'),
            onPressed: _busy ? null : _requestCode,
            child: _busy ? _progress() : const Text('إرسال رمز التحقق'),
          ),
        ],
      ),
    );
  }

  Widget _buildResetForm() {
    return Form(
      key: _resetFormKey,
      child: ListView(
        children: [
          Text(
            'أدخل رمز التحقق',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 12),
          Text(
            'إذا كان الحساب مؤهلاً، أرسلنا رمزاً إلى ${_emailController.text.trim()}.',
          ),
          const SizedBox(height: 24),
          TextFormField(
            key: const Key('passwordResetCode'),
            controller: _codeController,
            keyboardType: TextInputType.number,
            textInputAction: TextInputAction.next,
            decoration: const InputDecoration(labelText: 'رمز التحقق'),
            validator: (value) {
              final length = value?.trim().length ?? 0;
              if (length < 4 || length > 10) {
                return 'أدخل رمز التحقق';
              }
              return null;
            },
          ),
          const SizedBox(height: 12),
          TextFormField(
            key: const Key('resetNewPassword'),
            controller: _newPasswordController,
            obscureText: true,
            textInputAction: TextInputAction.next,
            autofillHints: const [AutofillHints.newPassword],
            decoration: const InputDecoration(
              labelText: 'كلمة المرور الجديدة',
            ),
            validator: _validateNewPassword,
          ),
          const SizedBox(height: 12),
          TextFormField(
            key: const Key('resetConfirmPassword'),
            controller: _confirmPasswordController,
            obscureText: true,
            textInputAction: TextInputAction.done,
            decoration: const InputDecoration(
              labelText: 'تأكيد كلمة المرور الجديدة',
            ),
            validator: (value) => value != _newPasswordController.text
                ? 'كلمتا المرور غير متطابقتين'
                : null,
            onFieldSubmitted: (_) {
              if (!_busy) _resetPassword();
            },
          ),
          _errorMessage(),
          const SizedBox(height: 20),
          FilledButton(
            key: const Key('resetPassword'),
            onPressed: _busy ? null : _resetPassword,
            child:
                _busy ? _progress() : const Text('تعيين كلمة المرور الجديدة'),
          ),
          const SizedBox(height: 8),
          TextButton(
            onPressed: _busy ? null : () => _requestCode(resend: true),
            child: const Text('إعادة إرسال الرمز'),
          ),
          TextButton(
            onPressed: _busy ? null : _changeEmail,
            child: const Text('استخدام بريد إلكتروني آخر'),
          ),
        ],
      ),
    );
  }
}
