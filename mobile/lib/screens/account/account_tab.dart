import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../auth/auth_service.dart';
import '../../l10n/api_error_messages.dart';
import '../../l10n/arabic_labels.dart';
import '../../models/dealer.dart';
import '../../theme.dart';
import '../../widgets/liquid_glass.dart';
import '../auth/complete_profile_screen.dart';
import '../auth/login_screen.dart';
import '../messages/inbox_screen.dart';
import 'change_password_screen.dart';
import 'my_listings_screen.dart';

class AccountTab extends StatefulWidget {
  const AccountTab({super.key});

  @override
  State<AccountTab> createState() => _AccountTabState();
}

class _AccountTabState extends State<AccountTab> {
  late Future<(Dealer, int)?> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<(Dealer, int)?> _load() async {
    final dealer = await AuthService.instance.refreshProfile();
    if (dealer == null) return null;

    var pageNumber = 0;
    var activeCount = 0;
    ApiPage<Map<String, dynamic>> page;
    do {
      page = await ApiClient.instance.getPage<Map<String, dynamic>>(
        '/api/listings/mine',
        query: {'page': pageNumber, 'size': 100},
        decodeItem: (item) => item as Map<String, dynamic>,
      );
      activeCount +=
          page.content.where((item) => item['status'] == 'ACTIVE').length;
      pageNumber++;
    } while (page.hasNext);

    return (dealer, activeCount);
  }

  Future<void> _refresh() async {
    setState(() {
      _future = _load();
    });
    await _future;
  }

  Future<void> _logout() async {
    await AuthService.instance.signOut();
  }

  Future<void> _completeProfile(Dealer dealer) async {
    final completed = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => CompleteProfileScreen(dealer: dealer),
      ),
    );
    if (completed == true && mounted) _refresh();
  }

  Future<void> _changePassword() async {
    final changed = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => const ChangePasswordScreen(),
      ),
    );
    if (changed == true && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('تم حفظ كلمة المرور الجديدة.'),
        ),
      );
    }
  }

  Future<void> _deleteAccount(Dealer dealer) async {
    // Local accounts return their password; Google accounts return '' as a confirm
    // sentinel and re-authenticate with Google inside AuthService.deleteAccount.
    final result = await showDialog<String>(
      context: context,
      builder: (_) => _DeleteAccountDialog(hasPassword: dealer.hasPassword),
    );
    if (result == null) return;

    try {
      await AuthService.instance.deleteAccount(
        password: dealer.hasPassword ? result : null,
      );
      // The session is cleared inside deleteAccount; the tab rebuilds logged-out.
    } catch (error) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(localizedApiError(error))),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.transparent,
      appBar: AppBar(title: const Text('الحساب')),
      body: FutureBuilder<(Dealer, int)?>(
        future: _future,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            final error = snapshot.error!;
            final reference = apiErrorReference(error);
            return LiquidEmptyState(
              icon: Icons.cloud_off_rounded,
              title: localizedApiError(error),
              message: reference ?? 'اسحب للأسفل أو اضغط للمحاولة مجدداً.',
              action: FilledButton.icon(
                onPressed: _refresh,
                icon: const Icon(Icons.refresh_rounded),
                label: const Text('إعادة المحاولة'),
              ),
            );
          }
          final data = snapshot.data;
          if (data == null) {
            return LiquidEmptyState(
              icon: Icons.person_rounded,
              title: 'سوقك الخاص بتجربة مخصصة',
              message:
                  'سجّل الدخول لإدارة إعلاناتك ورسائلك وسياراتك المفضلة وملف البائع.',
              action: SizedBox(
                width: 220,
                child: FilledButton.icon(
                  icon: const Icon(Icons.login_rounded),
                  label: const Text('تسجيل الدخول'),
                  onPressed: () async {
                    final loggedIn = await Navigator.of(context).push<bool>(
                      MaterialPageRoute(builder: (_) => const LoginScreen()),
                    );
                    if (loggedIn == true && mounted) _refresh();
                  },
                ),
              ),
            );
          }

          final (dealer, activeCount) = data;
          final unlimited = dealer.maxActiveListings < 0;
          final quotaRatio = unlimited
              ? 0.0
              : (activeCount / dealer.maxActiveListings).clamp(0, 1).toDouble();
          final city = dealer.city?.trim();
          final phone = dealer.phone?.trim();
          final contactDetails = [
            if (city != null && city.isNotEmpty) city,
            if (phone != null && phone.isNotEmpty) phone,
          ].join(' • ');

          return RefreshIndicator(
            onRefresh: _refresh,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 116),
              children: [
                LiquidGlass(
                  child: Row(
                    children: [
                      Container(
                        width: 60,
                        height: 60,
                        decoration: const BoxDecoration(
                          shape: BoxShape.circle,
                          gradient: LinearGradient(
                            begin: Alignment.topLeft,
                            end: Alignment.bottomRight,
                            colors: [
                              AppColors.cyan,
                              AppColors.blue,
                              AppColors.violet,
                            ],
                          ),
                        ),
                        alignment: Alignment.center,
                        child: Text(
                          dealer.name.isNotEmpty
                              ? dealer.name[0].toUpperCase()
                              : '?',
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 22,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                      const SizedBox(width: 16),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(dealer.name,
                                style: Theme.of(context).textTheme.titleMedium),
                            Text(dealer.email,
                                style: Theme.of(context).textTheme.bodySmall),
                            Text(
                              contactDetails.isEmpty
                                  ? 'بيانات الملف غير مكتملة'
                                  : contactDetails,
                              style: Theme.of(context).textTheme.bodySmall,
                            ),
                          ],
                        ),
                      ),
                      Chip(
                        label: Text(
                          subscriptionTierLabel(dealer.subscriptionTier),
                        ),
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 12),
                if (dealer.needsProfileCompletion) ...[
                  LiquidGlass(
                    tint: AppColors.blue,
                    opacity: 0.12,
                    padding: EdgeInsets.zero,
                    child: ListTile(
                      leading: const Icon(Icons.contact_phone_rounded,
                          color: AppColors.blue),
                      title: const Text('إكمال ملف البائع'),
                      subtitle: const Text(
                        'أضف رقم الهاتف والمدينة قبل نشر أي إعلان.',
                      ),
                      trailing: const Icon(Icons.chevron_left_rounded),
                      onTap: () => _completeProfile(dealer),
                    ),
                  ),
                  const SizedBox(height: 12),
                ],
                LiquidGlass(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('الإعلانات النشطة',
                          style: Theme.of(context).textTheme.titleSmall),
                      const SizedBox(height: 8),
                      Text(
                        unlimited
                            ? '$activeCount مستخدم • غير محدود'
                            : 'تم استخدام $activeCount من ${dealer.maxActiveListings}',
                      ),
                      if (!unlimited) ...[
                        const SizedBox(height: 8),
                        ClipRRect(
                          borderRadius: BorderRadius.circular(10),
                          child: LinearProgressIndicator(
                            value: quotaRatio,
                            minHeight: 9,
                            backgroundColor: AppColors.blue.withOpacity(0.12),
                            color: AppColors.blue,
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
                const SizedBox(height: 12),
                LiquidGlass(
                  padding: EdgeInsets.zero,
                  child: Column(
                    children: [
                      ListTile(
                        leading: const Icon(Icons.view_list_rounded,
                            color: AppColors.blue),
                        title: const Text('إعلاناتي'),
                        trailing: const Icon(Icons.chevron_left_rounded),
                        onTap: () => Navigator.of(context)
                            .push(
                              MaterialPageRoute(
                                  builder: (_) => const MyListingsScreen()),
                            )
                            .then((_) => _refresh()),
                      ),
                      const Divider(height: 1),
                      ListTile(
                        leading: const Icon(Icons.chat_bubble_rounded,
                            color: AppColors.cyan),
                        title: const Text('الرسائل'),
                        trailing: const Icon(Icons.chevron_left_rounded),
                        onTap: () => Navigator.of(context).push(
                          MaterialPageRoute(
                              builder: (_) => const InboxScreen()),
                        ),
                      ),
                      const Divider(height: 1),
                      ListTile(
                        leading: const Icon(
                          Icons.lock_rounded,
                          color: AppColors.violet,
                        ),
                        title: const Text('كلمة المرور'),
                        subtitle: const Text('تغيير أو تعيين كلمة المرور'),
                        trailing: const Icon(Icons.chevron_left_rounded),
                        onTap: _changePassword,
                      ),
                      const Divider(height: 1),
                      ListTile(
                        leading: const Icon(
                          Icons.delete_forever_rounded,
                          color: Colors.redAccent,
                        ),
                        title: const Text('حذف الحساب'),
                        subtitle: const Text('حذف حسابك وكل بياناتك نهائياً'),
                        trailing: const Icon(Icons.chevron_left_rounded),
                        onTap: () => _deleteAccount(dealer),
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 12),
                OutlinedButton.icon(
                  onPressed: _logout,
                  icon: const Icon(Icons.logout_rounded),
                  label: const Text('تسجيل الخروج'),
                ),
              ],
            ),
          );
        },
      ),
    );
  }
}

/// Confirms permanent account deletion, collecting a password for local accounts.
///
/// Pops `null` on cancel. On confirm it pops the entered password for local
/// accounts, or an empty string for Google accounts (which re-authenticate with
/// Google after the dialog closes).
class _DeleteAccountDialog extends StatefulWidget {
  const _DeleteAccountDialog({required this.hasPassword});

  final bool hasPassword;

  @override
  State<_DeleteAccountDialog> createState() => _DeleteAccountDialogState();
}

class _DeleteAccountDialogState extends State<_DeleteAccountDialog> {
  final _formKey = GlobalKey<FormState>();
  final _passwordController = TextEditingController();

  @override
  void dispose() {
    _passwordController.dispose();
    super.dispose();
  }

  void _confirm() {
    if (widget.hasPassword && !_formKey.currentState!.validate()) return;
    Navigator.of(context).pop(
      widget.hasPassword ? _passwordController.text : '',
    );
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('حذف الحساب نهائياً'),
      content: Form(
        key: _formKey,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text(
              'سيتم حذف حسابك وإعلاناتك ومحادثاتك وسياراتك المفضلة نهائياً. '
              'لا يمكن التراجع عن هذا الإجراء.',
            ),
            if (widget.hasPassword) ...[
              const SizedBox(height: 16),
              TextFormField(
                controller: _passwordController,
                obscureText: true,
                autofocus: true,
                decoration: const InputDecoration(
                  labelText: 'كلمة المرور للتأكيد',
                ),
                validator: (value) => (value == null || value.isEmpty)
                    ? 'أدخل كلمة المرور لتأكيد الحذف'
                    : null,
              ),
            ] else ...[
              const SizedBox(height: 12),
              const Text('سيُطلب منك تأكيد هويتك عبر Google.'),
            ],
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('إلغاء'),
        ),
        FilledButton(
          style: FilledButton.styleFrom(backgroundColor: Colors.redAccent),
          onPressed: _confirm,
          child: const Text('حذف نهائياً'),
        ),
      ],
    );
  }
}
