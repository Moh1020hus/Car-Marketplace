import 'package:flutter/material.dart';

import '../models/listing.dart';
import '../screens/listing/listing_detail_screen.dart';
import '../theme.dart';
import 'liquid_glass.dart';

class ListingGridCard extends StatelessWidget {
  final Listing listing;
  final VoidCallback? onTap;

  const ListingGridCard({
    super.key,
    required this.listing,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final brightness = Theme.of(context).brightness;
    final isDark = brightness == Brightness.dark;
    final price = listing.priceUsd.endsWith('.00')
        ? listing.priceUsd.substring(0, listing.priceUsd.length - 3)
        : listing.priceUsd;
    final mileage = listing.mileageKm == null
        ? null
        : '${_formatNumber(listing.mileageKm!)} كم';

    return Container(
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
                    if (listing.coverImageUrl != null)
                      Image.network(
                        listing.coverImageUrl!,
                        fit: BoxFit.cover,
                        errorBuilder: (context, error, stackTrace) =>
                            const _CarPlaceholder(
                          width: double.infinity,
                          height: double.infinity,
                        ),
                      )
                    else
                      const _CarPlaceholder(
                        width: double.infinity,
                        height: double.infinity,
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
                            color: AppColors.amber,
                            borderRadius: BorderRadius.circular(99),
                          ),
                          child: const Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(
                                Icons.bolt_rounded,
                                color: Colors.black,
                                size: 15,
                              ),
                              SizedBox(width: 2),
                              Text(
                                'مميز',
                                style: TextStyle(
                                  color: Colors.black,
                                  fontSize: 11,
                                  fontWeight: FontWeight.w800,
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
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '${listing.make} ${listing.model}',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style:
                            Theme.of(context).textTheme.titleMedium?.copyWith(
                                  fontWeight: FontWeight.w800,
                                  fontSize: 15,
                                ),
                      ),
                      const SizedBox(height: AppSpacing.xs),
                      Text(
                        r'$' + price,
                        textDirection: TextDirection.ltr,
                        style: Theme.of(context).textTheme.titleLarge?.copyWith(
                              color: AppColors.blue,
                              fontWeight: FontWeight.w900,
                              fontSize: 21,
                            ),
                      ),
                      const Spacer(),
                      Text(
                        [
                          if (mileage != null) mileage,
                          listing.year.toString(),
                        ].join(' • '),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              color: isDark
                                  ? AppColors.feedMetadata
                                  : Theme.of(context).colorScheme.outline,
                              fontWeight: FontWeight.w600,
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
                                : Theme.of(context).colorScheme.outline,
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
                                        : Theme.of(context).colorScheme.outline,
                                  ),
                            ),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _openListing(BuildContext context) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => ListingDetailScreen(listingId: listing.id),
      ),
    );
  }

  String _formatNumber(int value) {
    final digits = value.toString();
    return digits.replaceAllMapped(
      RegExp(r'\B(?=(\d{3})+(?!\d))'),
      (_) => ',',
    );
  }
}

class ListingCard extends StatelessWidget {
  final Listing listing;
  final VoidCallback? onTap;

  const ListingCard({super.key, required this.listing, this.onTap});

  @override
  Widget build(BuildContext context) {
    final price = listing.priceUsd.endsWith('.00')
        ? listing.priceUsd.substring(0, listing.priceUsd.length - 3)
        : listing.priceUsd;

    return LiquidGlass(
      padding: const EdgeInsets.all(10),
      borderRadius: BorderRadius.circular(22),
      onTap: onTap ??
          () {
            Navigator.of(context).push(
              MaterialPageRoute(
                builder: (_) => ListingDetailScreen(listingId: listing.id),
              ),
            );
          },
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.center,
        children: [
          ClipRRect(
            borderRadius: BorderRadius.circular(16),
            child: listing.coverImageUrl != null
                ? Image.network(
                    listing.coverImageUrl!,
                    width: 94,
                    height: 94,
                    fit: BoxFit.cover,
                    errorBuilder: (context, error, stackTrace) =>
                        const _CarPlaceholder(),
                  )
                : const _CarPlaceholder(),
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
                        padding: const EdgeInsets.all(5),
                        decoration: BoxDecoration(
                          color: AppColors.amber.withOpacity(0.16),
                          shape: BoxShape.circle,
                        ),
                        child: const Icon(
                          Icons.bolt_rounded,
                          color: AppColors.amber,
                          size: 17,
                        ),
                      ),
                  ],
                ),
                const SizedBox(height: 8),
                Text(
                  r'$' + price,
                  style: Theme.of(context).textTheme.titleLarge?.copyWith(
                        color: AppColors.blue,
                        fontWeight: FontWeight.w800,
                      ),
                ),
                const SizedBox(height: 7),
                Row(
                  children: [
                    Icon(
                      Icons.location_on_rounded,
                      size: 15,
                      color: Theme.of(context)
                          .colorScheme
                          .onSurface
                          .withOpacity(0.54),
                    ),
                    const SizedBox(width: 4),
                    Expanded(
                      child: Text(
                        listing.city,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              color: Theme.of(context)
                                  .colorScheme
                                  .onSurface
                                  .withOpacity(0.66),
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
            color: Theme.of(context).colorScheme.onSurface.withOpacity(0.38),
          ),
        ],
      ),
    );
  }
}

class _CarPlaceholder extends StatelessWidget {
  final double width;
  final double height;

  const _CarPlaceholder({
    this.width = 94,
    this.height = 94,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      width: width,
      height: height,
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [
            AppColors.blue.withOpacity(0.30),
            AppColors.violet.withOpacity(0.18),
          ],
        ),
      ),
      child: Icon(
        Icons.directions_car_filled_rounded,
        size: 38,
        color: Theme.of(context).colorScheme.onSurface.withOpacity(0.82),
      ),
    );
  }
}
