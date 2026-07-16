import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../auth/email_verification_service.dart';
import '../../l10n/api_error_messages.dart';

class EmailVerificationScreen extends StatefulWidget {
  const EmailVerificationScreen({
    super.key,
    required this.email,
    this.autoRequestCode = false,
    this.verificationService,
  });

  final String email;
  final bool autoRequestCode;
  final EmailVerificationService? verificationService;

  @override
  State<EmailVerificationScreen> createState() =>
      _EmailVerificationScreenState();
}

class _EmailVerificationScreenState extends State<EmailVerificationScreen> {
  final _formKey = GlobalKey<FormState>();
  final _codeController = TextEditingController();
  bool _busy = false;
  String? _error;

  EmailVerificationService get _verificationService =>
      widget.verificationService ?? EmailVerificationService.instance;

  @override
  void initState() {
    super.initState();
    if (widget.autoRequestCode) {
      WidgetsBinding.instance.addPostFrameCallback((_) {
        _requestCode(showConfirmation: false);
      });
    }
  }

  @override
  void dispose() {
    _codeController.dispose();
    super.dispose();
  }

  Future<void> _requestCode({bool showConfirmation = true}) async {
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await _verificationService.requestCode(widget.email);
      if (!mounted || !showConfirmation) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
            content: Text('تم إرسال رمز تحقق جديد إلى بريدك الإلكتروني.')),
      );
    } catch (error) {
      if (mounted) {
        setState(() => _error = localizedApiErrorWithReference(error));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _confirm() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await _verificationService.confirmCode(
        email: widget.email,
        code: _codeController.text.trim(),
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

  String? _validateCode(String? value) {
    final length = value?.trim().length ?? 0;
    if (length < 4 || length > 10) return 'أدخل رمز التحقق';
    return null;
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('تأكيد البريد الإلكتروني')),
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Form(
            key: _formKey,
            child: ListView(
              children: [
                Text(
                  'تحقق من بريدك الإلكتروني',
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                const SizedBox(height: 12),
                Text(
                  'أرسلنا رمز تحقق إلى ${widget.email}. أدخل الرمز لتفعيل حسابك.',
                ),
                const SizedBox(height: 24),
                TextFormField(
                  key: const Key('emailVerificationCode'),
                  controller: _codeController,
                  keyboardType: TextInputType.number,
                  textInputAction: TextInputAction.done,
                  autofillHints: const [AutofillHints.oneTimeCode],
                  decoration: const InputDecoration(labelText: 'رمز التحقق'),
                  validator: _validateCode,
                  onFieldSubmitted: (_) {
                    if (!_busy) _confirm();
                  },
                ),
                if (_error != null) ...[
                  const SizedBox(height: 12),
                  Text(
                    _error!,
                    style:
                        TextStyle(color: Theme.of(context).colorScheme.error),
                  ),
                ],
                const SizedBox(height: 20),
                FilledButton(
                  key: const Key('confirmEmailVerification'),
                  onPressed: _busy ? null : _confirm,
                  child: _busy
                      ? const SizedBox(
                          width: 20,
                          height: 20,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : const Text('تأكيد البريد الإلكتروني'),
                ),
                const SizedBox(height: 8),
                TextButton(
                  key: const Key('resendEmailVerification'),
                  onPressed: _busy ? null : _requestCode,
                  child: const Text('إعادة إرسال الرمز'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
