import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../auth/auth_service.dart';
import '../../l10n/api_error_messages.dart';
import '../../widgets/liquid_glass.dart';
import '../account/my_listings_screen.dart';
import '../auth/complete_profile_screen.dart';
import '../auth/login_screen.dart';
import '../listing/add_edit_listing_screen.dart';

class SellTab extends StatefulWidget {
  const SellTab({super.key});

  @override
  State<SellTab> createState() => _SellTabState();
}

class _SellTabState extends State<SellTab> {
  late Future<bool> _loggedInFuture;

  @override
  void initState() {
    super.initState();
    _loggedInFuture = ApiClient.instance.isLoggedIn;
  }

  void _refresh() => setState(() {
        _loggedInFuture = ApiClient.instance.isLoggedIn;
      });

  Future<void> _openNewListing() async {
    try {
      final dealer = await AuthService.instance.refreshProfile();
      if (dealer == null) {
        _refresh();
        return;
      }
      if (!mounted) return;

      if (dealer.needsProfileCompletion) {
        final completed = await Navigator.of(context).push<bool>(
          MaterialPageRoute(
            builder: (_) => CompleteProfileScreen(dealer: dealer),
          ),
        );
        if (completed != true || !mounted) return;
      }

      await Navigator.of(context).push(
        MaterialPageRoute(builder: (_) => const AddEditListingScreen()),
      );
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(error))),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.transparent,
      appBar: AppBar(title: const Text('بيع')),
      body: FutureBuilder<bool>(
        future: _loggedInFuture,
        builder: (context, snapshot) {
          if (!snapshot.hasData) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.data == false) {
            return LiquidEmptyState(
              icon: Icons.key_rounded,
              title: 'ابدأ رحلة البيع',
              message:
                  'سجّل الدخول لإنشاء إعلانات مميزة وإدارة الاستفسارات والوصول إلى مشترين جادين.',
              action: SizedBox(
                width: 240,
                child: FilledButton.icon(
                  onPressed: () async {
                    final loggedIn = await Navigator.of(context).push<bool>(
                      MaterialPageRoute(builder: (_) => const LoginScreen()),
                    );
                    if (loggedIn == true && mounted) _refresh();
                  },
                  icon: const Icon(Icons.login_rounded),
                  label: const Text('تسجيل الدخول للمتابعة'),
                ),
              ),
            );
          }
          return LiquidEmptyState(
            icon: Icons.directions_car_filled_rounded,
            title: 'هل أنت مستعد لبيع سيارتك؟',
            message:
                'أنشئ إعلاناً جذاباً خلال دقائق وتواصل مع المشترين بسهولة.',
            action: SizedBox(
              width: 280,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  FilledButton.icon(
                    onPressed: _openNewListing,
                    icon: const Icon(Icons.add_rounded),
                    label: const Text('إضافة إعلان جديد'),
                  ),
                  const SizedBox(height: 10),
                  OutlinedButton.icon(
                    onPressed: () => Navigator.of(context).push(
                      MaterialPageRoute(
                          builder: (_) => const MyListingsScreen()),
                    ),
                    icon: const Icon(Icons.view_list_rounded),
                    label: const Text('إدارة إعلاناتي'),
                  ),
                ],
              ),
            ),
          );
        },
      ),
    );
  }
}
