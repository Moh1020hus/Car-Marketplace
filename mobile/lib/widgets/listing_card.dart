import 'package:flutter/material.dart';

import '../l10n/formatters.dart';
import '../models/listing.dart';
import '../screens/listing/listing_detail_screen.dart';
import '../theme.dart';
import 'liquid_glass.dart';
import 'listing_image.dart';

class PremiumFeaturedBadge extends StatelessWidget {
  final double fontSize;

  const PremiumFeaturedBadge({super.key, this.fontSize = 10});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 3),
      decoration: BoxDecoration(
        color: Colors.transparent,
        borderRadius: BorderRadius.circular(AppRadii.badge),
        border: Border.all(color: AppColors.champagne, width: 0.7),
      ),
      child: Text(
        '\u2022 \u0645\u0645\u064a\u0632',
        style: TextStyle(
          color: AppColors.champagne,
          fontSize: fontSize,
          fontWeight: FontWeight.w600,
        ),
      ),
    );
  }
}

/// Reads a listing as one coherent phrase for screen readers, e.g.
/// "تويوتا كورولا ٢٠٢٠، ١٥٬٠٠٠ دولار، دمشق".
String listingSemanticsLabel(Listing listing) {
  final price = toArabicDigits(formatPrice(listing.priceUsd));
  final year = toArabicDigits('${listing.year}');
  return '${listing.make} ${listing.model} $year، $price دولار، '
      '${listing.city}';
}

class ListingGridCard extends StatelessWidget {
  final Listing listing;
  final VoidCallback? onTap;

  /// Hero tag for the cover image, forwarded to the detail screen so the
  /// image flies into the gallery. Must be unique per visible surface —
  /// screens showing the same listing twice pass different namespaces
  /// (e.g. 'feed-3' vs 'boosted-3'). Null disables the hero.
  final String? heroTag;

  const ListingGridCard({
    super.key,
    required this.listing,
    this.onTap,
    this.heroTag,
  });

  @override
  Widget build(BuildContext context) {
    final brightness = Theme.of(context).brightness;
    final isDark = brightness == Brightness.dark;
    final price = formatPrice(listing.priceUsd);
    final mileage = listing.mileageKm == null
        ? null
        : '${formatNumber(listing.mileageKm!)} كم';

    return Semantics(
      button: true,
      label: listingSemanticsLabel(listing),
      excludeSemantics: true,
      child: Container(
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(AppRadii.card),
          boxShadow: AppShadows.feedCard(brightness),
        ),
        child: Material(
          color: isDark ? AppColors.feedCardDark : AppColors.feedCardLight,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(AppRadii.card),
            side: BorderSide(
              color: isDark
                  ? AppColors.feedCardBorderDark
                  : Colors.black.withOpacity(0.06),
            ),
          ),
          clipBehavior: Clip.antiAlias,
          child: InkWell(
            onTap: onTap ?? () => _openListing(context),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                AspectRatio(
                  aspectRatio: 4 / 3,
                  child: Stack(
                    fit: StackFit.expand,
                    children: [
                      _withHero(
                        ListingPhoto(
                          url: listing.coverImageUrl,
                          width: double.infinity,
                          height: double.infinity,
                          memCacheWidth: ListingPhotoSizes.gridCard,
                        ),
                      ),
                      const DecoratedBox(
                        decoration: BoxDecoration(
                          gradient: LinearGradient(
                            begin: Alignment.topCenter,
                            end: Alignment.bottomCenter,
                            colors: [Colors.transparent, Color(0x52000000)],
                            stops: [0.58, 1],
                          ),
                        ),
                      ),
                      if (listing.boosted)
                        PositionedDirectional(
                          top: AppSpacing.sm,
                          start: AppSpacing.sm,
                          child: Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: AppSpacing.xs,
                              vertical: AppSpacing.xxs,
                            ),
                            decoration: BoxDecoration(
                              color: Colors.black.withOpacity(0.64),
                              borderRadius:
                                  BorderRadius.circular(AppRadii.badge),
                              border: Border.all(
                                color: AppColors.champagne,
                                width: 0.7,
                              ),
                            ),
                            child: const Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Text(
                                  '\u2022 ',
                                  style: TextStyle(
                                    color: AppColors.champagne,
                                    fontSize: 11,
                                    fontWeight: FontWeight.w600,
                                  ),
                                ),
                                Text(
                                  'مميز',
                                  style: TextStyle(
                                    color: AppColors.champagne,
                                    fontSize: 11,
                                    fontWeight: FontWeight.w600,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
                Expanded(
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: AppSpacing.sm,
                      vertical: AppSpacing.xs,
                    ),
                    // The grid slot is a fixed aspect ratio, so scale the text
                    // block down (rather than overflow) at large system font
                    // sizes. LayoutBuilder gives the block a bounded width so
                    // the single-line texts still ellipsize before shrinking.
                    child: LayoutBuilder(
                      builder: (context, constraints) => FittedBox(
                        fit: BoxFit.scaleDown,
                        alignment: AlignmentDirectional.topStart,
                        child: SizedBox(
                          width: constraints.maxWidth,
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Text(
                                '${listing.make} ${listing.model}',
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium
                                    ?.copyWith(
                                      fontWeight: FontWeight.w600,
                                      fontSize: 15,
                                    ),
                              ),
                              const SizedBox(height: AppSpacing.xs),
                              Text(
                                r'$' + price,
                                textDirection: TextDirection.ltr,
                                style: Theme.of(context)
                                    .textTheme
                                    .titleLarge
                                    ?.copyWith(
                                      color: Theme.of(context)
                                          .colorScheme
                                          .onSurface,
                                      fontWeight: FontWeight.w700,
                                      fontSize: 21,
                                    ),
                              ),
                              const SizedBox(height: AppSpacing.xs),
                              Text(
                                [
                                  if (mileage != null) mileage,
                                  listing.year.toString(),
                                ].join(' • '),
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: Theme.of(context)
                                    .textTheme
                                    .bodySmall
                                    ?.copyWith(
                                      color: isDark
                                          ? AppColors.feedMetadata
                                          : Theme.of(context)
                                              .colorScheme
                                              .outline,
                                      fontWeight: FontWeight.w300,
                                    ),
                              ),
                              const SizedBox(height: AppSpacing.xxs),
                              Row(
                                children: [
                                  Icon(
                                    Icons.location_on_rounded,
                                    size: 14,
                                    color: isDark
                                        ? AppColors.feedMetadata
                                        : Theme.of(context)
                                            .colorScheme
                                            .outline,
                                  ),
                                  const SizedBox(width: AppSpacing.xxs),
                                  Expanded(
                                    child: Text(
                                      listing.city,
                                      maxLines: 1,
                                      overflow: TextOverflow.ellipsis,
                                      style: Theme.of(context)
                                          .textTheme
                                          .bodySmall
                                          ?.copyWith(
                                            color: isDark
                                                ? AppColors.feedMetadata
                                                : Theme.of(context)
                                                    .colorScheme
                                                    .outline,
                                          ),
                                    ),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _withHero(Widget child) =>
      heroTag == null ? child : Hero(tag: heroTag!, child: child);

  void _openListing(BuildContext context) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => ListingDetailScreen(
          listingId: listing.id,
          heroTag: heroTag,
          coverImageUrl: listing.coverImageUrl,
        ),
      ),
    );
  }
}

class ListingCard extends StatelessWidget {
  final Listing listing;
  final VoidCallback? onTap;

  /// See [ListingGridCard.heroTag].
  final String? heroTag;

  const ListingCard({
    super.key,
    required this.listing,
    this.onTap,
    this.heroTag,
  });

  @override
  Widget build(BuildContext context) {
    final price = formatPrice(listing.priceUsd);

    return Semantics(
      button: true,
      label: listingSemanticsLabel(listing),
      excludeSemantics: true,
      child: LiquidGlass(
        padding: const EdgeInsets.all(10),
        borderRadius: BorderRadius.circular(AppRadii.card),
        onTap: onTap ??
            () {
              Navigator.of(context).push(
                MaterialPageRoute(
                  builder: (_) => ListingDetailScreen(
                    listingId: listing.id,
                    heroTag: heroTag,
                    coverImageUrl: listing.coverImageUrl,
                  ),
                ),
              );
            },
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.center,
          children: [
            _withHero(
              ClipRRect(
                borderRadius: BorderRadius.circular(AppRadii.image),
                child: ListingPhoto(
                  url: listing.coverImageUrl,
                  width: 94,
                  height: 94,
                  memCacheWidth: ListingPhotoSizes.rowThumb,
                ),
              ),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Text(
                          '${listing.year} ${listing.make} ${listing.model}',
                          style: Theme.of(context).textTheme.titleMedium,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                      if (listing.boosted)
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 7,
                            vertical: 3,
                          ),
                          decoration: BoxDecoration(
                            color: Colors.transparent,
                            borderRadius: BorderRadius.circular(AppRadii.badge),
                            border: Border.all(
                              color: AppColors.champagne,
                              width: 0.7,
                            ),
                          ),
                          child: const Text(
                            '\u2022 \u0645\u0645\u064a\u0632',
                            style: TextStyle(
                              color: AppColors.champagne,
                              fontSize: 10,
                              fontWeight: FontWeight.w600,
                            ),
                          ),
                        ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Text(
                    r'$' + price,
                    style: Theme.of(context).textTheme.titleLarge?.copyWith(
                          color: Theme.of(context).colorScheme.onSurface,
                          fontWeight: FontWeight.w700,
                        ),
                  ),
                  const SizedBox(height: 7),
                  Row(
                    children: [
                      Icon(
                        Icons.location_on_rounded,
                        size: 15,
                        color: AppSemantics.of(context).emphasisMedium,
                      ),
                      const SizedBox(width: 4),
                      Expanded(
                        child: Text(
                          listing.city,
                          style: Theme.of(context)
                              .textTheme
                              .bodySmall
                              ?.copyWith(
                                color: AppSemantics.of(context).emphasisMedium,
                              ),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            const SizedBox(width: 6),
            Icon(
              Icons.chevron_left_rounded,
              color: AppSemantics.of(context).emphasisLow,
            ),
          ],
        ),
      ),
    );
  }

  Widget _withHero(Widget child) =>
      heroTag == null ? child : Hero(tag: heroTag!, child: child);
}
