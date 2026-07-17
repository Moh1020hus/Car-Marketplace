import 'package:flutter/material.dart';
import '../../theme.dart';
import '../../api/api_client.dart';
import '../../haptics.dart';
import '../../l10n/api_error_messages.dart';
import '../../l10n/arabic_labels.dart';
import '../../l10n/formatters.dart';
import '../../models/listing.dart';
import '../../models/public_dealer.dart';
import '../../saved/saved_listings_service.dart';
import '../../models/vehicle_options.dart';
import '../../widgets/listing_card.dart';
import '../../widgets/listing_image.dart';
import '../../widgets/liquid_glass.dart';
import '../../widgets/motion.dart';
import '../../widgets/skeleton.dart';
import '../../widgets/status_chip.dart';

class ListingDetailScreen extends StatefulWidget {
  final int listingId;

  /// Hero tag shared with the card image that opened this screen.
  final String? heroTag;

  /// Cover image shown while loading so the Hero flight has somewhere to
  /// land before the gallery data arrives.
  final String? coverImageUrl;

  const ListingDetailScreen({
    super.key,
    required this.listingId,
    this.heroTag,
    this.coverImageUrl,
  });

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
      await AppHaptics.light();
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
            return SingleChildScrollView(
              physics: const NeverScrollableScrollPhysics(),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  // Real cover under the Hero so the card image flies here;
                  // kept outside the Shimmer so the photo isn't swept.
                  if (widget.heroTag != null)
                    Hero(
                      tag: widget.heroTag!,
                      child: SizedBox(
                        height: 260,
                        child: ListingPhoto(
                          url: widget.coverImageUrl,
                          width: double.infinity,
                          memCacheWidth: ListingPhotoSizes.gallery,
                        ),
                      ),
                    ),
                  Shimmer(
                    child: SkeletonDetail(showGallery: widget.heroTag == null),
                  ),
                ],
              ),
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
                          '\$${formatPrice(detail.priceUsd)}',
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
                            StatusChip(
                              label: listingStatusLabel(detail.status),
                              tone: StatusTone.values
                                  .byName(listingStatusTone(detail.status)),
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
                                heroTag: 'similar-${listing.id}',
                                onTap: () {
                                  Navigator.of(context).pushReplacement(
                                    MaterialPageRoute(
                                      builder: (_) => ListingDetailScreen(
                                        listingId: listing.id,
                                        heroTag: 'similar-${listing.id}',
                                        coverImageUrl: listing.coverImageUrl,
                                      ),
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
                      tooltip: _saved ? 'إزالة من المفضلة' : 'حفظ في المفضلة',
                      icon: AnimatedSaveIcon(saved: _saved),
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

  void _openFullscreenGallery(List<ListingImage> images, int index) {
    Navigator.of(context).push(
      PageRouteBuilder<void>(
        opaque: false,
        transitionDuration: const Duration(milliseconds: 200),
        reverseTransitionDuration: const Duration(milliseconds: 200),
        pageBuilder: (_, __, ___) => _FullscreenGallery(
          images: images,
          initialIndex: index,
          onPageChanged: (i) {
            // Keep the inline gallery on the same photo as the viewer.
            setState(() => _imagePage = i);
            if (_pageController.hasClients) _pageController.jumpToPage(i);
          },
        ),
        transitionsBuilder: (_, animation, __, child) =>
            FadeTransition(opacity: animation, child: child),
      ),
    );
  }

  Widget _buildGallery(List<ListingImage> images) {
    if (images.isEmpty) {
      final placeholder = Container(
        height: 260,
        color: Theme.of(context).colorScheme.surfaceContainerHighest,
        child: const Center(child: Icon(Icons.directions_car, size: 64)),
      );
      return widget.heroTag == null
          ? placeholder
          : Hero(tag: widget.heroTag!, child: placeholder);
    }
    return SizedBox(
      height: 260,
      child: Stack(
        children: [
          PageView.builder(
            controller: _pageController,
            itemCount: images.length,
            onPageChanged: (i) => setState(() => _imagePage = i),
            itemBuilder: (context, index) {
              Widget photo = ListingPhoto(
                url: images[index].url,
                fit: BoxFit.cover,
                width: double.infinity,
                memCacheWidth: ListingPhotoSizes.gallery,
              );
              if (index == 0 && widget.heroTag != null) {
                photo = Hero(tag: widget.heroTag!, child: photo);
              }
              return Semantics(
                button: true,
                label: 'عرض الصورة بحجم كامل',
                child: GestureDetector(
                  key: Key('galleryImage-$index'),
                  onTap: () => _openFullscreenGallery(images, index),
                  child: photo,
                ),
              );
            },
          ),
          if (images.length > 1)
            PositionedDirectional(
              start: 12,
              bottom: 12,
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: Colors.black54,
                  borderRadius: BorderRadius.circular(AppRadii.badge),
                ),
                child: Text(
                  '${_imagePage + 1}/${images.length}',
                  style: const TextStyle(color: Colors.white, fontSize: 12),
                ),
              ),
            ),
          if (images.length > 1 && images.length <= 8)
            PositionedDirectional(
              start: 0,
              end: 0,
              bottom: 12,
              child: Center(
                child: _GalleryDots(
                  count: images.length,
                  index: _imagePage,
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
      child: LiquidGlass.panel(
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
                    'عضو ${arabicTimeAgo(seller.createdAt)}',
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                ],
              ),
            ),
            StatusChip(
              label: subscriptionTierLabel(seller.subscriptionTier),
              tone: StatusTone.info,
              icon: Icons.verified_user_rounded,
            ),
          ],
        ),
      ),
    );
  }
}

/// Animated page-indicator dots for galleries with few images (≤8);
/// the active dot stretches into a pill.
class _GalleryDots extends StatelessWidget {
  final int count;
  final int index;

  const _GalleryDots({required this.count, required this.index});

  @override
  Widget build(BuildContext context) {
    final duration = MediaQuery.disableAnimationsOf(context)
        ? Duration.zero
        : const Duration(milliseconds: 200);
    return Container(
      key: const Key('galleryDots'),
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 5),
      decoration: BoxDecoration(
        color: Colors.black38,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          for (var i = 0; i < count; i++)
            AnimatedContainer(
              duration: duration,
              curve: Curves.easeOutCubic,
              margin: const EdgeInsets.symmetric(horizontal: 2),
              width: i == index ? 16 : 6,
              height: 6,
              decoration: BoxDecoration(
                color: i == index ? Colors.white : Colors.white54,
                borderRadius: BorderRadius.circular(3),
              ),
            ),
        ],
      ),
    );
  }
}

/// Black immersive photo viewer: pinch-zoom per page, horizontal paging
/// shared with the inline gallery, swipe-down to dismiss when not zoomed.
class _FullscreenGallery extends StatefulWidget {
  final List<ListingImage> images;
  final int initialIndex;
  final ValueChanged<int> onPageChanged;

  const _FullscreenGallery({
    required this.images,
    required this.initialIndex,
    required this.onPageChanged,
  });

  @override
  State<_FullscreenGallery> createState() => _FullscreenGalleryState();
}

class _FullscreenGalleryState extends State<_FullscreenGallery> {
  late final PageController _controller =
      PageController(initialPage: widget.initialIndex);
  final _transformation = TransformationController();
  late int _index = widget.initialIndex;
  bool _zoomed = false;
  double _dragOffset = 0;
  bool _dragging = false;

  @override
  void initState() {
    super.initState();
    _transformation.addListener(() {
      final zoomed = _transformation.value.getMaxScaleOnAxis() > 1.01;
      if (zoomed != _zoomed) setState(() => _zoomed = zoomed);
    });
  }

  @override
  void dispose() {
    _controller.dispose();
    _transformation.dispose();
    super.dispose();
  }

  void _handleDragUpdate(DragUpdateDetails details) {
    setState(() {
      _dragging = true;
      _dragOffset += details.delta.dy;
    });
  }

  void _handleDragEnd(DragEndDetails details) {
    final velocity = details.primaryVelocity ?? 0;
    if (_dragOffset.abs() > 120 || velocity.abs() > 700) {
      Navigator.of(context).pop();
    } else {
      setState(() {
        _dragging = false;
        _dragOffset = 0;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final size = MediaQuery.sizeOf(context);
    final backdropOpacity =
        (1 - _dragOffset.abs() / (size.height * 0.6)).clamp(0.4, 1.0);
    return Scaffold(
      backgroundColor: Colors.black.withOpacity(backdropOpacity),
      body: GestureDetector(
        onVerticalDragUpdate: _zoomed ? null : _handleDragUpdate,
        onVerticalDragEnd: _zoomed ? null : _handleDragEnd,
        child: Stack(
          children: [
            AnimatedSlide(
              offset: Offset(0, _dragOffset / size.height),
              duration:
                  _dragging ? Duration.zero : const Duration(milliseconds: 200),
              curve: Curves.easeOutCubic,
              child: PageView.builder(
                controller: _controller,
                physics: _zoomed ? const NeverScrollableScrollPhysics() : null,
                itemCount: widget.images.length,
                onPageChanged: (i) {
                  setState(() => _index = i);
                  _transformation.value = Matrix4.identity();
                  widget.onPageChanged(i);
                },
                itemBuilder: (context, index) => InteractiveViewer(
                  transformationController:
                      index == _index ? _transformation : null,
                  panEnabled: _zoomed,
                  maxScale: 4,
                  child: Center(
                    child: ListingPhoto(
                      url: widget.images[index].url,
                      fit: BoxFit.contain,
                      width: double.infinity,
                      memCacheWidth: ListingPhotoSizes.gallery,
                    ),
                  ),
                ),
              ),
            ),
            SafeArea(
              child: Padding(
                padding: const EdgeInsets.all(8),
                child: Row(
                  children: [
                    IconButton(
                      onPressed: () => Navigator.of(context).pop(),
                      tooltip: 'إغلاق',
                      icon:
                          const Icon(Icons.close_rounded, color: Colors.white),
                    ),
                    const Spacer(),
                    Container(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 10, vertical: 4),
                      decoration: BoxDecoration(
                        color: Colors.black54,
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: Text(
                        '${_index + 1}/${widget.images.length}',
                        style:
                            const TextStyle(color: Colors.white, fontSize: 12),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
