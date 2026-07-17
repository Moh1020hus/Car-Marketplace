import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../haptics.dart';
import '../../l10n/api_error_messages.dart';
import '../../l10n/arabic_labels.dart';
import '../../l10n/formatters.dart';
import '../../models/listing.dart';
import '../listing/add_edit_listing_screen.dart';
import '../listing/listing_detail_screen.dart';
import '../../widgets/empty_state.dart';
import '../../widgets/listing_card.dart';
import '../../widgets/skeleton.dart';
import '../../widgets/status_chip.dart';

class MyListingsScreen extends StatefulWidget {
  const MyListingsScreen({super.key});

  @override
  State<MyListingsScreen> createState() => _MyListingsScreenState();
}

class _MyListingsScreenState extends State<MyListingsScreen> {
  late Future<List<Listing>> _future;
  bool _hasMore = false;
  bool _loadingMore = false;
  int _nextPage = 0;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<Listing>> _load() async {
    final page = await ApiClient.instance.getPage<Listing>(
      '/api/listings/mine',
      query: {'page': 0, 'size': 20},
      decodeItem: (item) => Listing.fromJson(item as Map<String, dynamic>),
    );
    _hasMore = page.hasNext;
    _nextPage = page.number + 1;
    return page.content;
  }

  Future<void> _loadMore() async {
    if (_loadingMore || !_hasMore) return;
    setState(() => _loadingMore = true);
    try {
      final current = await _future;
      final page = await ApiClient.instance.getPage<Listing>(
        '/api/listings/mine',
        query: {'page': _nextPage, 'size': 20},
        decodeItem: (item) => Listing.fromJson(item as Map<String, dynamic>),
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

  Future<void> _refresh() async {
    setState(() {
      _future = _load();
    });
    await _future;
  }

  Future<void> _act(Future<void> Function() action) async {
    try {
      await action();
      await _refresh();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('إعلاناتي')),
      body: RefreshIndicator(
        onRefresh: () {
          AppHaptics.light();
          return _refresh();
        },
        child: FutureBuilder<List<Listing>>(
          future: _future,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return Shimmer(
                child: ListView.separated(
                  physics: const NeverScrollableScrollPhysics(),
                  padding: const EdgeInsets.all(16),
                  itemCount: 6,
                  separatorBuilder: (_, __) => const SizedBox(height: 10),
                  itemBuilder: (_, __) => const SkeletonListTile(lines: 3),
                ),
              );
            }
            if (snapshot.hasError) {
              return EmptyState(
                icon: Icons.cloud_off_rounded,
                title: localizedApiError(snapshot.error!),
                subtitle: apiErrorReference(snapshot.error!) ??
                    'تحقق من اتصالك وحاول مرة أخرى.',
                ctaLabel: 'إعادة المحاولة',
                ctaIcon: Icons.refresh_rounded,
                onCta: _refresh,
              );
            }
            final listings = snapshot.data ?? [];
            if (listings.isEmpty) {
              return EmptyState(
                icon: Icons.directions_car_filled_rounded,
                title: 'لم تنشر أي إعلانات بعد',
                subtitle:
                    'أنشئ أول إعلان لك وابدأ باستقبال استفسارات المشترين.',
                ctaLabel: 'إضافة إعلان',
                ctaIcon: Icons.add_rounded,
                onCta: () async {
                  final created = await Navigator.of(context).push<bool>(
                    MaterialPageRoute(
                      builder: (_) => const AddEditListingScreen(),
                    ),
                  );
                  if (created == true) _refresh();
                },
              );
            }
            return ListView.separated(
              padding: const EdgeInsets.all(16),
              itemCount: listings.length + (_hasMore ? 1 : 0),
              separatorBuilder: (_, __) => const SizedBox(height: 10),
              itemBuilder: (context, index) {
                if (index == listings.length) {
                  return Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      OutlinedButton.icon(
                        onPressed: _loadingMore ? null : _loadMore,
                        icon: _loadingMore
                            ? const SizedBox(
                                width: 16,
                                height: 16,
                                child:
                                    CircularProgressIndicator(strokeWidth: 2),
                              )
                            : const Icon(Icons.expand_more_rounded),
                        label: const Text('عرض المزيد'),
                      ),
                      if (_loadingMore) ...const [
                        SizedBox(height: 10),
                        Shimmer(child: SkeletonListTile(lines: 3)),
                      ],
                    ],
                  );
                }
                return _MyListingCard(
                  listing: listings[index],
                  onEdit: () async {
                    final changed = await Navigator.of(context).push<bool>(
                      MaterialPageRoute(
                        builder: (_) =>
                            AddEditListingScreen(listingId: listings[index].id),
                      ),
                    );
                    if (changed == true) _refresh();
                  },
                  onMarkSold: () => _act(
                    () => ApiClient.instance
                        .post('/api/listings/${listings[index].id}/mark-sold'),
                  ),
                  onBoost: () {
                    AppHaptics.light();
                    _act(
                      () => ApiClient.instance
                          .post('/api/listings/${listings[index].id}/boost'),
                    );
                  },
                  onDelete: () => _act(
                    () => ApiClient.instance
                        .delete('/api/listings/${listings[index].id}'),
                  ),
                );
              },
            );
          },
        ),
      ),
    );
  }
}

class _MyListingCard extends StatelessWidget {
  final Listing listing;
  final VoidCallback onEdit;
  final VoidCallback onMarkSold;
  final VoidCallback onBoost;
  final VoidCallback onDelete;

  const _MyListingCard({
    required this.listing,
    required this.onEdit,
    required this.onMarkSold,
    required this.onBoost,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => Navigator.of(context).push(
          MaterialPageRoute(
              builder: (_) => ListingDetailScreen(listingId: listing.id)),
        ),
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      '${listing.year} ${listing.make} ${listing.model}',
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                  ),
                  if (listing.boosted) const PremiumFeaturedBadge(),
                ],
              ),
              const SizedBox(height: 4),
              Text('\$${formatPrice(listing.priceUsd)} • ${listing.city}'),
              const SizedBox(height: 8),
              StatusChip(
                label: listingStatusLabel(listing.status),
                tone: StatusTone.values
                    .byName(listingStatusTone(listing.status)),
              ),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                children: [
                  if (listing.status == 'ACTIVE') ...[
                    OutlinedButton(
                      onPressed: onEdit,
                      child: const Text('تعديل'),
                    ),
                    OutlinedButton(
                      onPressed: onMarkSold,
                      child: const Text('تحديد كمباع'),
                    ),
                    OutlinedButton(
                      onPressed: listing.boosted ? null : onBoost,
                      child: const Text('ترويج'),
                    ),
                  ],
                  OutlinedButton(
                    onPressed: () => _confirmDelete(context),
                    style: OutlinedButton.styleFrom(
                        foregroundColor: Theme.of(context).colorScheme.error),
                    child: const Text('حذف'),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _confirmDelete(BuildContext context) {
    showDialog(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('حذف الإعلان؟'),
        content: Text(
          'سيتم حذف إعلان ${listing.year} ${listing.make} ${listing.model} نهائياً.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext),
            child: const Text('إلغاء'),
          ),
          TextButton(
            onPressed: () {
              Navigator.pop(dialogContext);
              onDelete();
            },
            child: const Text('حذف'),
          ),
        ],
      ),
    );
  }
}
