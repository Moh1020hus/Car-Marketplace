import 'package:flutter/material.dart';
import '../../theme.dart';
import '../../api/api_client.dart';
import '../../l10n/api_error_messages.dart';
import '../../l10n/arabic_labels.dart';
import '../../models/listing.dart';
import '../../models/public_dealer.dart';
import '../../saved/saved_listings_service.dart';
import '../../models/vehicle_options.dart';
import '../../widgets/listing_card.dart';
import '../../widgets/liquid_glass.dart';
import '../../widgets/skeleton.dart';

class ListingDetailScreen extends StatefulWidget {
  final int listingId;

  const ListingDetailScreen({super.key, required this.listingId});

  @override
  State<ListingDetailScreen> createState() => _ListingDetailScreenState();
}

class _ListingDetailData {
  final ListingDetail detail;
  final List<ListingImage> images;
  final PublicDealer seller;
  final List<Listing> similar;

  _ListingDetailData({
    required this.detail,
    required this.images,
    required this.seller,
    required this.similar,
  });
}

class _ListingDetailScreenState extends State<ListingDetailScreen> {
  late Future<_ListingDetailData> _detailFuture;
  final _pageController = PageController();
  int _imagePage = 0;
  bool _saved = false;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _detailFuture = _fetchDetail();
  }

  @override
  void dispose() {
    _pageController.dispose();
    super.dispose();
  }

  Future<_ListingDetailData> _fetchDetail() async {
    final detailJson =
        await ApiClient.instance.get('/api/listings/${widget.listingId}');
    final detail = ListingDetail.fromJson(detailJson as Map<String, dynamic>);

    final imagesJson = await ApiClient.instance
        .get('/api/listings/${widget.listingId}/images');
    final images = (imagesJson as List<dynamic>)
        .map((item) => ListingImage.fromJson(item as Map<String, dynamic>))
        .toList();

    final dealerJson =
        await ApiClient.instance.get('/api/dealers/${detail.dealerId}');
    final seller = PublicDealer.fromJson(dealerJson as Map<String, dynamic>);

    final similarPage = await ApiClient.instance.getPage<Listing>(
      '/api/listings',
      query: {'make': detail.make, 'size': 8},
      decodeItem: (item) => Listing.fromJson(item as Map<String, dynamic>),
    );
    final similar = similarPage.content
        .where((listing) => listing.id != detail.id)
        .toList();

    return _ListingDetailData(
        detail: detail, images: images, seller: seller, similar: similar);
  }

  Future<void> _toggleSave() async {
    if (!await ApiClient.instance.isLoggedIn) {
      if (mounted) _promptLogin();
      return;
    }
    setState(() => _busy = true);
    try {
      if (_saved) {
        await SavedListingsService.instance.unsave(widget.listingId);
      } else {
        await SavedListingsService.instance.save(widget.listingId);
      }
      setState(() => _saved = !_saved);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _contactDealer() async {
    if (!await ApiClient.instance.isLoggedIn) {
      if (mounted) _promptLogin();
      return;
    }
    final message = await _askMessage();
    if (message == null || message.trim().isEmpty) return;
    try {
      await ApiClient.instance.post(
        '/api/listings/${widget.listingId}/conversations',
        body: {'message': message.trim()},
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('تم إرسال الرسالة، راجع صندوق الرسائل')),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    }
  }

  Future<String?> _askMessage() {
    final controller =
        TextEditingController(text: 'مرحباً، هل ما زالت السيارة متاحة؟');
    return showDialog<String>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('مراسلة البائع'),
        content: TextField(
          controller: controller,
          maxLines: 3,
          autofocus: true,
          decoration: const InputDecoration(border: OutlineInputBorder()),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext),
            child: const Text('إلغاء'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(dialogContext, controller.text),
            child: const Text('إرسال'),
          ),
        ],
      ),
    );
  }

  void _promptLogin() {
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(
        content: Text('سجّل الدخول أولاً من تبويب الحساب'),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('تفاصيل الإعلان')),
      body: FutureBuilder<_ListingDetailData>(
        future: _detailFuture,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const SingleChildScrollView(
              physics: NeverScrollableScrollPhysics(),
              child: Shimmer(child: SkeletonDetail()),
            );
          }
          if (snapshot.hasError) {
            final error = snapshot.error!;
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      localizedApiErrorWithReference(error),
                      textAlign: TextAlign.center,
                    ),
                    const SizedBox(height: 12),
                    FilledButton.icon(
                      onPressed: () => setState(() {
                        _detailFuture = _fetchDetail();
                      }),
                      icon: const Icon(Icons.refresh_rounded),
                      label: const Text('إعادة المحاولة'),
                    ),
                  ],
                ),
              ),
            );
          }
          final data = snapshot.data!;
          final detail = data.detail;
          return Stack(
            children: [
              ListView(
                padding: const EdgeInsets.only(bottom: 96),
                children: [
                  _buildGallery(data.images),
                  Padding(
                    padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            Expanded(
                              child: Text(
                                '${detail.year} ${detail.make} ${detail.model}',
                                style:
                                    Theme.of(context).textTheme.headlineSmall,
                              ),
                            ),
                            if (detail.boosted)
                              const PremiumFeaturedBadge(fontSize: 11),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          '\$${detail.priceUsd}',
                          style: Theme.of(context)
                              .textTheme
                              .headlineMedium
                              ?.copyWith(
                                fontWeight: FontWeight.w800,
                                color: Theme.of(context).colorScheme.primary,
                              ),
                        ),
                        const SizedBox(height: 8),
                        Row(
                          children: [
                            Icon(Icons.location_on_outlined,
                                size: 18,
                                color: Theme.of(context).colorScheme.outline),
                            const SizedBox(width: 4),
                            Text(detail.city,
                                style: Theme.of(context).textTheme.bodyMedium),
                            const SizedBox(width: 12),
                            Chip(
                              label: Text(listingStatusLabel(detail.status)),
                              visualDensity: VisualDensity.compact,
                              materialTapTargetSize:
                                  MaterialTapTargetSize.shrinkWrap,
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                  const Padding(
                    padding: EdgeInsets.fromLTRB(16, 20, 16, 8),
                    child: Divider(height: 1),
                  ),
                  _buildQuickSpecs(detail),
                  if (detail.description != null &&
                      detail.description!.isNotEmpty)
                    _Section(
                      icon: Icons.notes,
                      title: 'وصف السيارة',
                      child: Text(detail.description!,
                          style: Theme.of(context).textTheme.bodyLarge),
                    ),
                  _Section(
                    icon: Icons.storefront_outlined,
                    title: 'البائع',
                    child: _SellerCard(seller: data.seller),
                  ),
                  if (data.similar.isNotEmpty)
                    _Section(
                      icon: Icons.directions_car_outlined,
                      title: 'سيارات مشابهة',
                      padHorizontal: false,
                      child: SizedBox(
                        height: 190,
                        child: ListView.separated(
                          scrollDirection: Axis.horizontal,
                          padding: const EdgeInsets.symmetric(horizontal: 16),
                          itemCount: data.similar.length,
                          separatorBuilder: (_, __) =>
                              const SizedBox(width: 10),
                          itemBuilder: (context, index) {
                            final listing = data.similar[index];
                            return SizedBox(
                              width: 260,
                              child: ListingCard(
                                listing: listing,
                                onTap: () {
                                  Navigator.of(context).pushReplacement(
                                    MaterialPageRoute(
                                      builder: (_) => ListingDetailScreen(
                                          listingId: listing.id),
                                    ),
                                  );
                                },
                              ),
                            );
                          },
                        ),
                      ),
                    ),
                ],
              ),
              Positioned(
                left: 16,
                right: 16,
                bottom: 16,
                child: Row(
                  children: [
                    IconButton.filledTonal(
                      onPressed: _busy ? null : _toggleSave,
                      icon:
                          Icon(_saved ? Icons.favorite : Icons.favorite_border),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: _contactDealer,
                        icon: const Icon(Icons.chat_bubble_outline),
                        label: const Text('مراسلة البائع'),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  Widget _buildGallery(List<ListingImage> images) {
    if (images.isEmpty) {
      return Container(
        height: 260,
        color: Theme.of(context).colorScheme.surfaceContainerHighest,
        child: const Center(child: Icon(Icons.directions_car, size: 64)),
      );
    }
    return SizedBox(
      height: 260,
      child: Stack(
        children: [
          PageView.builder(
            controller: _pageController,
            itemCount: images.length,
            onPageChanged: (i) => setState(() => _imagePage = i),
            itemBuilder: (context, index) => Image.network(
              images[index].url,
              fit: BoxFit.cover,
              width: double.infinity,
              errorBuilder: (context, error, stackTrace) => Container(
                color: Theme.of(context).colorScheme.surfaceContainerHighest,
                child: const Center(
                    child: Icon(Icons.broken_image_outlined, size: 48)),
              ),
            ),
          ),
          if (images.length > 1)
            Positioned(
              right: 12,
              bottom: 12,
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: Colors.black54,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Text(
                  '${_imagePage + 1}/${images.length}',
                  style: const TextStyle(color: Colors.white, fontSize: 12),
                ),
              ),
            ),
        ],
      ),
    );
  }

  Widget _buildQuickSpecs(ListingDetail detail) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primarySpecs = <(IconData, String, String)>[
      (
        Icons.speed_rounded,
        'المسافة المقطوعة',
        detail.mileageKm == null ? 'غير محدد' : '${detail.mileageKm} كم'
      ),
      (Icons.calendar_today_outlined, 'سنة الصنع', '${detail.year}'),
      (
        Icons.local_gas_station_outlined,
        'نوع الوقود',
        detail.fuelType == null ? 'غير محدد' : titleCase(detail.fuelType!)
      ),
      (
        Icons.settings_outlined,
        'ناقل الحركة',
        detail.transmission == null
            ? 'غير محدد'
            : titleCase(detail.transmission!)
      ),
    ];
    final additionalSpecs = <(String, String)>[
      if (detail.bodyType != null) ('نوع الهيكل', titleCase(detail.bodyType!)),
      if (detail.condition != null) ('الحالة', titleCase(detail.condition!)),
    ];

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 20, 16, 8),
      child: LiquidGlass(
        tint: isDark ? Colors.white : AppColors.linen,
        opacity: isDark ? 0.04 : 0.72,
        blur: 16,
        borderColor: isDark
            ? Colors.white.withOpacity(0.08)
            : AppColors.charcoal.withOpacity(0.08),
        borderWidth: 1,
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Container(
                  width: 34,
                  height: 34,
                  decoration: BoxDecoration(
                    color: AppColors.iceBlue.withOpacity(0.13),
                    borderRadius: BorderRadius.circular(9),
                  ),
                  child: const Icon(
                    Icons.dashboard_customize_outlined,
                    color: AppColors.iceBlue,
                    size: 18,
                  ),
                ),
                const SizedBox(width: 10),
                Text(
                  'المواصفات الرئيسية',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ],
            ),
            const SizedBox(height: 14),
            LayoutBuilder(
              builder: (context, constraints) {
                return GridView.count(
                  crossAxisCount: 2,
                  shrinkWrap: true,
                  physics: const NeverScrollableScrollPhysics(),
                  childAspectRatio: constraints.maxWidth >= 520 ? 2.4 : 1.55,
                  mainAxisSpacing: 8,
                  crossAxisSpacing: 8,
                  children: [
                    for (final (icon, label, value) in primarySpecs)
                      _SpecTile(icon: icon, label: label, value: value),
                  ],
                );
              },
            ),
            if (additionalSpecs.isNotEmpty) ...[
              const SizedBox(height: 12),
              Divider(
                color: isDark
                    ? Colors.white.withOpacity(0.07)
                    : AppColors.charcoal.withOpacity(0.08),
              ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final (label, value) in additionalSpecs)
                    _AdditionalSpec(label: label, value: value),
                ],
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _SpecTile extends StatelessWidget {
  final IconData icon;
  final String label;
  final String value;

  const _SpecTile(
      {required this.icon, required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Container(
      padding: const EdgeInsets.all(10),
      decoration: BoxDecoration(
        color: isDark
            ? Colors.white.withOpacity(0.022)
            : Colors.white.withOpacity(0.54),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(
          color: isDark
              ? Colors.white.withOpacity(0.06)
              : AppColors.charcoal.withOpacity(0.07),
          width: 0.7,
        ),
      ),
      child: Row(
        children: [
          Container(
            width: 36,
            height: 36,
            decoration: BoxDecoration(
              color: AppColors.iceBlue.withOpacity(0.15),
              borderRadius: BorderRadius.circular(9),
            ),
            child: Icon(icon, size: 19, color: AppColors.iceBlue),
          ),
          const SizedBox(width: 8),
          Expanded(
            child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  label,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.bodySmall?.copyWith(
                        color: Theme.of(context).textTheme.bodySmall?.color,
                      ),
                ),
                const SizedBox(height: 2),
                Text(
                  value,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        fontWeight: FontWeight.w600,
                        color: Theme.of(context).colorScheme.onSurface,
                      ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _AdditionalSpec extends StatelessWidget {
  final String label;
  final String value;

  const _AdditionalSpec({required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 8),
      decoration: BoxDecoration(
        color: isDark
            ? Colors.white.withOpacity(0.025)
            : Colors.white.withOpacity(0.54),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(
          color: isDark
              ? Colors.white.withOpacity(0.07)
              : AppColors.charcoal.withOpacity(0.07),
          width: 0.7,
        ),
      ),
      child: RichText(
        text: TextSpan(
          style: Theme.of(context).textTheme.bodySmall,
          children: [
            TextSpan(
              text: '$label  ',
              style: TextStyle(
                color: Theme.of(context).textTheme.bodySmall?.color,
              ),
            ),
            TextSpan(
              text: value,
              style: TextStyle(
                color: Theme.of(context).colorScheme.onSurface,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Section extends StatelessWidget {
  final IconData icon;
  final String title;
  final Widget child;
  final bool padHorizontal;

  const _Section({
    required this.icon,
    required this.title,
    required this.child,
    this.padHorizontal = true,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(top: 20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
            child: Row(
              children: [
                Icon(icon,
                    size: 20, color: Theme.of(context).colorScheme.outline),
                const SizedBox(width: 8),
                Text(title, style: Theme.of(context).textTheme.titleMedium),
              ],
            ),
          ),
          Padding(
            padding: EdgeInsets.symmetric(horizontal: padHorizontal ? 16 : 0),
            child: child,
          ),
        ],
      ),
    );
  }
}

class _SellerCard extends StatelessWidget {
  final PublicDealer seller;

  const _SellerCard({required this.seller});

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Row(
          children: [
            CircleAvatar(
              radius: 24,
              child: Text(
                  seller.name.isNotEmpty ? seller.name[0].toUpperCase() : '?'),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(seller.name,
                      style: Theme.of(context).textTheme.titleSmall),
                  const SizedBox(height: 2),
                  Text(
                    seller.city?.trim().isNotEmpty == true
                        ? seller.city!.trim()
                        : 'المدينة غير مضافة',
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                  Text(
                    'عضو منذ ${seller.createdAt.year}',
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                ],
              ),
            ),
            Chip(
              avatar: const Icon(Icons.verified_user_rounded, size: 16),
              label: Text(subscriptionTierLabel(seller.subscriptionTier)),
            ),
          ],
        ),
      ),
    );
  }
}
