import 'dart:async';

import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../l10n/api_error_messages.dart';
import '../../models/listing.dart';
import '../../saved/saved_listings_service.dart';
import '../../widgets/liquid_glass.dart';
import '../../widgets/listing_card.dart';
import '../../widgets/skeleton.dart';
import '../auth/login_screen.dart';

class SavedTab extends StatefulWidget {
  const SavedTab({super.key});

  @override
  State<SavedTab> createState() => _SavedTabState();
}

class _SavedTabState extends State<SavedTab> {
  late Future<List<Listing>?> _future;
  bool _hasMore = false;
  bool _loadingMore = false;
  int _nextPage = 0;
  late final StreamSubscription<int> _savedListingsSubscription;

  @override
  void initState() {
    super.initState();
    _future = _load();
    _savedListingsSubscription =
        SavedListingsService.instance.changes.listen((_) {
      if (mounted) unawaited(_refresh());
    });
  }

  @override
  void dispose() {
    _savedListingsSubscription.cancel();
    super.dispose();
  }

  Future<List<Listing>?> _load() async {
    if (!await ApiClient.instance.isLoggedIn) return null;
    final page = await ApiClient.instance.getPage<Listing>(
      '/api/saved-listings',
      query: {'page': 0, 'size': 20},
      decodeItem: (item) => Listing.fromJson(
        (item as Map<String, dynamic>)['listing'] as Map<String, dynamic>,
      ),
    );
    _hasMore = page.hasNext;
    _nextPage = page.number + 1;
    return page.content;
  }

  Future<void> _refresh() async {
    setState(() {
      _future = _load();
    });
    await _future;
  }

  Future<void> _loadMore() async {
    if (_loadingMore || !_hasMore) return;
    setState(() => _loadingMore = true);
    try {
      final current = await _future;
      if (current == null) return;
      final page = await ApiClient.instance.getPage<Listing>(
        '/api/saved-listings',
        query: {'page': _nextPage, 'size': 20},
        decodeItem: (item) => Listing.fromJson(
          (item as Map<String, dynamic>)['listing'] as Map<String, dynamic>,
        ),
      );
      if (!mounted) return;
      setState(() {
        _hasMore = page.hasNext;
        _nextPage = page.number + 1;
        _future = Future.value([...current, ...page.content]);
      });
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(error))),
        );
      }
    } finally {
      if (mounted) setState(() => _loadingMore = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.transparent,
      appBar: AppBar(title: const Text('المفضلة')),
      body: FutureBuilder<List<Listing>?>(
        future: _future,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return Shimmer(
              child: ListView.separated(
                physics: const NeverScrollableScrollPhysics(),
                padding: const EdgeInsets.fromLTRB(16, 4, 16, 116),
                itemCount: 6,
                separatorBuilder: (_, __) => const SizedBox(height: 10),
                itemBuilder: (_, __) => const SkeletonListTile(lines: 3),
              ),
            );
          }
          if (snapshot.hasError) {
            final error = snapshot.error!;
            return LiquidEmptyState(
              icon: Icons.cloud_off_rounded,
              title: localizedApiError(error),
              message: apiErrorReference(error) ??
                  'اسحب للأسفل أو اضغط للمحاولة مجدداً.',
              action: FilledButton.icon(
                onPressed: _refresh,
                icon: const Icon(Icons.refresh_rounded),
                label: const Text('إعادة المحاولة'),
              ),
            );
          }
          final listings = snapshot.data;
          if (listings == null) {
            return _LoggedOutPrompt(onLoggedIn: _refresh);
          }
          if (listings.isEmpty) {
            return LiquidEmptyState(
              icon: Icons.favorite_rounded,
              title: 'مرآب أحلامك فارغ',
              message:
                  'احفظ السيارات التي تعجبك لتجدها هنا وتقارن بينها بسهولة.',
              action: OutlinedButton.icon(
                onPressed: _refresh,
                icon: const Icon(Icons.refresh_rounded),
                label: const Text('تحديث المفضلة'),
              ),
            );
          }
          return RefreshIndicator(
            onRefresh: _refresh,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 116),
              children: [
                for (final listing in listings) ...[
                  ListingCard(listing: listing, heroTag: 'saved-${listing.id}'),
                  const SizedBox(height: 10),
                ],
                if (_hasMore) ...[
                  OutlinedButton.icon(
                    onPressed: _loadingMore ? null : _loadMore,
                    icon: _loadingMore
                        ? const SizedBox(
                            width: 16,
                            height: 16,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : const Icon(Icons.expand_more_rounded),
                    label: const Text('عرض المزيد'),
                  ),
                  if (_loadingMore) ...const [
                    SizedBox(height: 10),
                    Shimmer(child: SkeletonListTile(lines: 3)),
                  ],
                ],
              ],
            ),
          );
        },
      ),
    );
  }
}

class _LoggedOutPrompt extends StatelessWidget {
  final VoidCallback onLoggedIn;

  const _LoggedOutPrompt({required this.onLoggedIn});

  @override
  Widget build(BuildContext context) {
    return LiquidEmptyState(
      icon: Icons.favorite_rounded,
      title: 'احتفظ بسياراتك المفضلة',
      message:
          'سجّل الدخول لحفظ الإعلانات ومقارنة الخيارات والعودة إليها من أي جهاز.',
      action: SizedBox(
        width: 220,
        child: FilledButton.icon(
          icon: const Icon(Icons.login_rounded),
          label: const Text('تسجيل الدخول'),
          onPressed: () async {
            final loggedIn = await Navigator.of(context).push<bool>(
              MaterialPageRoute(builder: (_) => const LoginScreen()),
            );
            if (loggedIn == true && context.mounted) onLoggedIn();
          },
        ),
      ),
    );
  }
}
