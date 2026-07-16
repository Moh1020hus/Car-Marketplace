import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../auth/password_service.dart';
import '../../l10n/api_error_messages.dart';

class ChangePasswordScreen extends StatefulWidget {
  const ChangePasswordScreen({
    super.key,
    this.passwordService,
  });

  final PasswordService? passwordService;

  @override
  State<ChangePasswordScreen> createState() => _ChangePasswordScreenState();
}

class _ChangePasswordScreenState extends State<ChangePasswordScreen> {
  final _formKey = GlobalKey<FormState>();
  final _currentPasswordController = TextEditingController();
  final _newPasswordController = TextEditingController();
  final _confirmPasswordController = TextEditingController();

  bool _busy = false;
  String? _error;

  PasswordService get _passwordService =>
      widget.passwordService ?? PasswordService.instance;

  @override
  void dispose() {
    _currentPasswordController.dispose();
    _newPasswordController.dispose();
    _confirmPasswordController.dispose();
    super.dispose();
  }

  String? _validateNewPassword(String? value) {
    final length = value?.length ?? 0;
    if (length < 8) return 'أدخل 8 أحرف على الأقل';
    if (length > 72) return 'الحد الأقصى 72 حرفاً';
    return null;
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final currentPassword = _currentPasswordController.text;
      await _passwordService.changePassword(
        currentPassword: currentPassword.isEmpty ? null : currentPassword,
        newPassword: _newPasswordController.text,
      );
      if (mounted) Navigator.of(context).pop(true);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error is ApiException && error.statusCode == 401
            ? 'كلمة المرور الحالية غير صحيحة.'
            : localizedApiErrorWithReference(error);
      });
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('كلمة المرور')),
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Form(
            key: _formKey,
            child: ListView(
              children: [
                Text(
                  'تغيير أو تعيين كلمة المرور',
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                const SizedBox(height: 12),
                const Text(
                  'أدخل كلمة المرور الحالية ثم اختر كلمة جديدة. إذا أنشأت حسابك باستخدام Google ولم تعيّن كلمة مرور من قبل، اترك الحقل الحالي فارغاً.',
                ),
                const SizedBox(height: 24),
                TextFormField(
                  key: const Key('currentPassword'),
                  controller: _currentPasswordController,
                  obscureText: true,
                  textInputAction: TextInputAction.next,
                  autofillHints: const [AutofillHints.password],
                  decoration: const InputDecoration(
                    labelText: 'كلمة المرور الحالية (اختيارية لحساب Google)',
                  ),
                ),
                const SizedBox(height: 12),
                TextFormField(
                  key: const Key('changeNewPassword'),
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
                  key: const Key('changeConfirmPassword'),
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
                    if (!_busy) _submit();
                  },
                ),
                if (_error != null) ...[
                  const SizedBox(height: 12),
                  Text(
                    _error!,
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.error,
                    ),
                  ),
                ],
                const SizedBox(height: 20),
                FilledButton(
                  key: const Key('changePassword'),
                  onPressed: _busy ? null : _submit,
                  child: _busy
                      ? const SizedBox(
                          width: 20,
                          height: 20,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : const Text('حفظ كلمة المرور'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
