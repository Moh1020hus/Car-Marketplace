import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../haptics.dart';
import '../../l10n/api_error_messages.dart';
import '../../models/listing.dart';
import '../../theme.dart';
import '../../widgets/empty_state.dart';
import '../../widgets/listing_card.dart';
import '../../widgets/liquid_glass.dart';
import '../../widgets/motion.dart';
import '../../widgets/skeleton.dart';
import '../../widgets/theme_toggle.dart';
import '../messages/inbox_screen.dart';

class HomeTab extends StatefulWidget {
  final VoidCallback onOpenSearch;
  final VoidCallback onOpenSell;
  final bool isDark;
  final VoidCallback onToggleTheme;

  const HomeTab({
    super.key,
    required this.onOpenSearch,
    required this.onOpenSell,
    required this.isDark,
    required this.onToggleTheme,
  });

  @override
  State<HomeTab> createState() => _HomeTabState();
}

class _HomeTabState extends State<HomeTab> {
  late Future<List<Listing>> _listingsFuture;

  @override
  void initState() {
    super.initState();
    _listingsFuture = _fetchListings();
  }

  bool _personalized = false;
  bool _loadingMore = false;
  bool _hasMore = false;
  int _nextPage = 0;

  /// The staggered first-page entrance plays once per screen lifetime — never
  /// again on pagination or pull-to-refresh.
  bool _entrancePlayed = false;

  /// Cross-fades the loading/error/data branches so skeletons dissolve into
  /// content instead of snapping. AnimatedSwitcher keeps its element across
  /// rebuilds; the child key change drives the 200 ms fade.
  Widget _dissolve(String key, Widget child) => AnimatedSwitcher(
        duration: const Duration(milliseconds: 200),
        switchInCurve: Curves.easeOutCubic,
        child: KeyedSubtree(key: ValueKey(key), child: child),
      );

  Future<List<Listing>> _fetchListings() async {
    _personalized = await ApiClient.instance.isLoggedIn;
    final page = await ApiClient.instance.getPage<Listing>(
      _personalized ? '/api/listings/recommended' : '/api/listings',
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
      final current = await _listingsFuture;
      final page = await ApiClient.instance.getPage<Listing>(
        _personalized ? '/api/listings/recommended' : '/api/listings',
        query: {'page': _nextPage, 'size': 20},
        decodeItem: (item) => Listing.fromJson(item as Map<String, dynamic>),
      );
      if (!mounted) return;
      setState(() {
        _hasMore = page.hasNext;
        _nextPage = page.number + 1;
        _listingsFuture = Future.value([...current, ...page.content]);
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
      _listingsFuture = _fetchListings();
    });
    await _listingsFuture;
  }

  Future<int> _unreadCount() async {
    if (!await ApiClient.instance.isLoggedIn) return 0;
    try {
      final page = await ApiClient.instance.getPage<Map<String, dynamic>>(
        '/api/conversations',
        query: {'size': 100},
        decodeItem: (item) => item as Map<String, dynamic>,
      );
      return page.content.fold<int>(0,
          (sum, item) => sum + ((item['unreadCount'] as num?)?.toInt() ?? 0));
    } catch (_) {
      return 0;
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.transparent,
      appBar: AppBar(
        toolbarHeight: 72,
        title: const Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text('سوق سيارات'),
            SizedBox(height: 2),
            Text(
              'اكتشف سيارتك القادمة',
              style: TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w500,
                letterSpacing: 0.1,
              ),
            ),
          ],
        ),
        actions: [
          Padding(
            padding: const EdgeInsetsDirectional.only(end: 8),
            child: FutureBuilder<int>(
              future: _unreadCount(),
              builder: (context, snapshot) {
                final unread = snapshot.data ?? 0;
                return LiquidGlass(
                  padding: EdgeInsets.zero,
                  borderRadius: BorderRadius.circular(18),
                  blur: 16,
                  child: IconButton(
                    tooltip: unread > 0
                        ? 'الرسائل، $unread غير مقروءة'
                        : 'الرسائل',
                    icon: Badge(
                      label: AnimatedSwitcher(
                        duration: const Duration(milliseconds: 200),
                        transitionBuilder: (child, animation) => ScaleTransition(
                          scale: animation,
                          child: child,
                        ),
                        child: Text('$unread', key: ValueKey(unread)),
                      ),
                      isLabelVisible: unread > 0,
                      child: const Icon(Icons.chat_bubble_rounded),
                    ),
                    onPressed: () => Navigator.of(context).push(
                      MaterialPageRoute(builder: (_) => const InboxScreen()),
                    ),
                  ),
                );
              },
            ),
          ),
          Padding(
            padding: const EdgeInsetsDirectional.only(end: 12),
            child: ThemeToggle(
              isDark: widget.isDark,
              onPressed: widget.onToggleTheme,
            ),
          ),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: () {
          AppHaptics.light();
          return _refresh();
        },
        child: FutureBuilder<List<Listing>>(
          future: _listingsFuture,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return _dissolve(
                'home-loading',
                CustomScrollView(
                  physics: const NeverScrollableScrollPhysics(),
                  slivers: [
                    SliverPadding(
                      padding: const EdgeInsets.fromLTRB(
                        AppSpacing.md,
                        AppSpacing.xs,
                        AppSpacing.md,
                        AppSpacing.sm,
                      ),
                      sliver: SliverToBoxAdapter(
                        child: _SearchBarStub(onTap: widget.onOpenSearch),
                      ),
                    ),
                    const SliverToBoxAdapter(child: _HomeFeedSkeleton()),
                  ],
                ),
              );
            }
            if (snapshot.hasError) {
              final error = snapshot.error!;
              final reference = apiErrorReference(error);
              return _dissolve(
                'home-error',
                EmptyState(
                  icon: Icons.cloud_off_rounded,
                  title: localizedApiError(error),
                  subtitle: reference ?? 'تحقق من اتصالك وحاول مرة أخرى.',
                  ctaLabel: 'إعادة المحاولة',
                  ctaIcon: Icons.refresh_rounded,
                  onCta: _refresh,
                ),
              );
            }
            final listings = snapshot.data ?? [];
            final boosted = listings.where((l) => l.boosted).toList();
            // Play the entrance once, after this first data frame renders.
            final playEntrance = !_entrancePlayed;
            if (playEntrance) {
              WidgetsBinding.instance.addPostFrameCallback((_) {
                _entrancePlayed = true;
              });
            }

            return _dissolve(
              'home-data',
              CustomScrollView(
                slivers: [
                SliverPadding(
                  padding: const EdgeInsets.fromLTRB(
                    AppSpacing.md,
                    AppSpacing.xs,
                    AppSpacing.md,
                    AppSpacing.sm,
                  ),
                  sliver: SliverToBoxAdapter(
                    child: _SearchBarStub(onTap: widget.onOpenSearch),
                  ),
                ),
                if (boosted.isNotEmpty) ...[
                  const SliverToBoxAdapter(
                    child: _SectionHeader(
                      title: 'إعلانات مميزة',
                      icon: Icons.auto_awesome_rounded,
                    ),
                  ),
                  SliverToBoxAdapter(
                    child: SizedBox(
                      height: 310,
                      child: ListView.separated(
                        scrollDirection: Axis.horizontal,
                        padding: const EdgeInsets.symmetric(
                          horizontal: AppSpacing.md,
                        ),
                        itemCount: boosted.length,
                        separatorBuilder: (_, __) =>
                            const SizedBox(width: AppSpacing.sm),
                        itemBuilder: (context, index) {
                          return SizedBox(
                            width: 210,
                            child: ListingGridCard(
                              listing: boosted[index],
                              heroTag: 'boosted-${boosted[index].id}',
                            ),
                          );
                        },
                      ),
                    ),
                  ),
                  const SliverToBoxAdapter(
                    child: SizedBox(height: AppSpacing.xs),
                  ),
                ],
                SliverToBoxAdapter(
                  child: _SectionHeader(
                    title: _personalized ? 'مقترحة لك' : 'أحدث الإعلانات',
                    icon: _personalized
                        ? Icons.explore_rounded
                        : Icons.schedule_rounded,
                  ),
                ),
                if (listings.isEmpty)
                  SliverToBoxAdapter(
                    child: EmptyState(
                      icon: Icons.directions_car_filled_rounded,
                      title: 'لا توجد إعلانات بعد',
                      subtitle:
                          'كن أول من يعرض سيارته في السوق وابدأ بالوصول إلى المشترين.',
                      ctaLabel: 'كن أول من يعرض سيارته',
                      ctaIcon: Icons.add_rounded,
                      onCta: widget.onOpenSell,
                    ),
                  )
                else
                  SliverPadding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: AppSpacing.md,
                    ),
                    sliver: SliverGrid(
                      gridDelegate:
                          const SliverGridDelegateWithMaxCrossAxisExtent(
                        maxCrossAxisExtent: 280,
                        mainAxisSpacing: AppSpacing.md,
                        crossAxisSpacing: AppSpacing.sm,
                        childAspectRatio: 0.68,
                      ),
                      delegate: SliverChildBuilderDelegate(
                        (context, index) => StaggeredEntrance(
                          index: index,
                          animate: playEntrance,
                          child: ListingGridCard(
                            listing: listings[index],
                            heroTag: 'feed-${listings[index].id}',
                          ),
                        ),
                        childCount: listings.length,
                      ),
                    ),
                  ),
                if (_hasMore)
                  SliverPadding(
                    padding: const EdgeInsets.fromLTRB(
                      AppSpacing.md,
                      AppSpacing.lg,
                      AppSpacing.md,
                      0,
                    ),
                    sliver: SliverToBoxAdapter(
                      child: OutlinedButton.icon(
                        onPressed: _loadingMore ? null : _loadMore,
                        icon: _loadingMore
                            ? const SizedBox(
                                width: 16,
                                height: 16,
                                child: CircularProgressIndicator(
                                  strokeWidth: 2,
                                ),
                              )
                            : const Icon(Icons.expand_more_rounded),
                        label: const Text('عرض المزيد'),
                      ),
                    ),
                  ),
                // The next page "materializes": skeleton cards below the
                // pagination button while it loads.
                if (_loadingMore)
                  SliverPadding(
                    padding: const EdgeInsets.fromLTRB(
                      AppSpacing.md,
                      AppSpacing.md,
                      AppSpacing.md,
                      0,
                    ),
                    sliver: SliverToBoxAdapter(
                      child: Shimmer(
                        child: GridView(
                          shrinkWrap: true,
                          physics: const NeverScrollableScrollPhysics(),
                          gridDelegate:
                              const SliverGridDelegateWithMaxCrossAxisExtent(
                            maxCrossAxisExtent: 280,
                            mainAxisSpacing: AppSpacing.md,
                            crossAxisSpacing: AppSpacing.sm,
                            childAspectRatio: 0.68,
                          ),
                          children: List.generate(
                            2,
                            (_) => const SkeletonGridCard(),
                          ),
                        ),
                      ),
                    ),
                  ),
                const SliverToBoxAdapter(child: SizedBox(height: 112)),
              ],
              ),
            );
          },
        ),
      ),
    );
  }
}

/// Loading placeholder for the home feed: mirrors the boosted strip and
/// listing grid slivers under one shimmer sweep.
class _HomeFeedSkeleton extends StatelessWidget {
  const _HomeFeedSkeleton();

  @override
  Widget build(BuildContext context) {
    return Shimmer(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Padding(
            padding: EdgeInsets.fromLTRB(16, 12, 16, 10),
            child: SkeletonLine(height: 14, widthFactor: 0.35),
          ),
          SizedBox(
            height: 310,
            child: ListView.separated(
              scrollDirection: Axis.horizontal,
              physics: const NeverScrollableScrollPhysics(),
              padding: const EdgeInsets.symmetric(horizontal: AppSpacing.md),
              itemCount: 3,
              separatorBuilder: (_, __) =>
                  const SizedBox(width: AppSpacing.sm),
              itemBuilder: (_, __) => const SizedBox(
                width: 210,
                child: SkeletonGridCard(),
              ),
            ),
          ),
          const SizedBox(height: AppSpacing.xs),
          const Padding(
            padding: EdgeInsets.fromLTRB(16, 12, 16, 10),
            child: SkeletonLine(height: 14, widthFactor: 0.35),
          ),
          GridView(
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            padding: const EdgeInsets.symmetric(horizontal: AppSpacing.md),
            gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
              maxCrossAxisExtent: 280,
              mainAxisSpacing: AppSpacing.md,
              crossAxisSpacing: AppSpacing.sm,
              childAspectRatio: 0.68,
            ),
            children: List.generate(4, (_) => const SkeletonGridCard()),
          ),
        ],
      ),
    );
  }
}

class _SearchBarStub extends StatelessWidget {
  final VoidCallback onTap;

  const _SearchBarStub({required this.onTap});

  @override
  Widget build(BuildContext context) {
    return LiquidGlass(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 15),
      borderRadius: BorderRadius.circular(AppRadii.card),
      onTap: onTap,
      child: Row(
        children: [
          const Icon(Icons.search_rounded, color: AppColors.champagne),
          const SizedBox(width: 11),
          Expanded(
            child: Text(
              'ابحث عن الماركة أو الطراز أو المدينة...',
              style: TextStyle(color: AppSemantics.of(context).emphasisMedium),
            ),
          ),
          Icon(
            Icons.tune_rounded,
            size: 19,
            color: AppSemantics.of(context).emphasisLow,
          ),
        ],
      ),
    );
  }
}

class _SectionHeader extends StatelessWidget {
  final String title;
  final IconData icon;

  const _SectionHeader({required this.title, required this.icon});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 10),
      child: Row(
        children: [
          Icon(icon, color: AppColors.champagne, size: 18),
          const SizedBox(width: 10),
          Text(title, style: Theme.of(context).textTheme.titleMedium),
        ],
      ),
    );
  }
}
