import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import '../theme.dart';
import 'skeleton.dart';

/// Decode-width presets per image slot, in physical pixels. Keeping these
/// close to the rendered size kills decode jank and memory spikes from
/// sellers' multi-MB photos.
abstract final class ListingPhotoSizes {
  static const gridCard = 600;
  static const rowThumb = 250;
  static const gallery = 1200;
}

/// The one place the app touches the image-caching package: disk-cached
/// download, sized decode, 200 ms fade-in, static skeleton placeholder, and
/// the shared car-placeholder fallback for missing/broken images.
class ListingPhoto extends StatelessWidget {
  final String? url;
  final double? width;
  final double? height;
  final BoxFit fit;

  /// Decode width in physical pixels; use a [ListingPhotoSizes] preset.
  final int? memCacheWidth;

  const ListingPhoto({
    super.key,
    required this.url,
    this.width,
    this.height,
    this.fit = BoxFit.cover,
    this.memCacheWidth,
  });

  @override
  Widget build(BuildContext context) {
    final url = this.url;
    if (url == null || url.isEmpty) {
      return CarPlaceholder(width: width, height: height);
    }
    return CachedNetworkImage(
      imageUrl: url,
      width: width,
      height: height,
      fit: fit,
      memCacheWidth: memCacheWidth,
      fadeInDuration: const Duration(milliseconds: 200),
      fadeInCurve: Curves.easeOutCubic,
      placeholder: (context, _) => SkeletonBox(
        width: width,
        height: height,
        borderRadius: BorderRadius.zero,
      ),
      errorWidget: (context, _, __) => CarPlaceholder(
        width: width,
        height: height,
      ),
    );
  }
}

/// Neutral car glyph shown where a listing photo is missing or failed to
/// load (previously private to listing_card.dart).
class CarPlaceholder extends StatelessWidget {
  final double? width;
  final double? height;

  const CarPlaceholder({super.key, this.width, this.height});

  @override
  Widget build(BuildContext context) {
    return Container(
      width: width,
      height: height,
      decoration: BoxDecoration(
        color: Theme.of(context).brightness == Brightness.dark
            ? AppColors.surface
            : AppColors.linen,
      ),
      child: Icon(
        Icons.directions_car_filled_rounded,
        size: 38,
        color: Theme.of(context).colorScheme.onSurface.withOpacity(0.82),
      ),
    );
  }
}

