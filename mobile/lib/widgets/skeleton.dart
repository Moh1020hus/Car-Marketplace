import 'package:flutter/material.dart';

import '../theme.dart';
import 'liquid_glass.dart';

/// Animates a single shimmer sweep over an entire skeleton subtree.
///
/// Wrap the whole placeholder layout (a screen's worth of skeleton cards) in
/// one [Shimmer] — it runs one [AnimationController] and paints the sweep via
/// a [ShaderMask], so a dozen placeholder cards never run a dozen tickers.
/// The sweep follows [Directionality] (right-to-left in Arabic) and is
/// skipped entirely when `MediaQuery.disableAnimations` is set.
class Shimmer extends StatefulWidget {
  final Widget child;
  final Duration period;

  const Shimmer({
    super.key,
    required this.child,
    this.period = const Duration(milliseconds: 1400),
  });

  @override
  State<Shimmer> createState() => _ShimmerState();
}

class _ShimmerState extends State<Shimmer>
    with SingleTickerProviderStateMixin {
  AnimationController? _controller;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (MediaQuery.disableAnimationsOf(context)) {
      _controller?.dispose();
      _controller = null;
    } else {
      _controller ??= AnimationController(vsync: this, duration: widget.period)
        ..repeat();
    }
  }

  @override
  void dispose() {
    _controller?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final controller = _controller;
    if (controller == null) {
      // Reduced motion: static bones, no sweep, no ticker.
      return widget.child;
    }
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final highlight = isDark
        ? AppColors.skeletonHighlightDark
        : AppColors.skeletonHighlightLight;
    final direction = Directionality.of(context);
    return AnimatedBuilder(
      animation: controller,
      child: RepaintBoundary(child: widget.child),
      builder: (context, child) => ShaderMask(
        blendMode: BlendMode.srcATop,
        shaderCallback: (bounds) => LinearGradient(
          colors: [
            highlight.withOpacity(0),
            highlight,
            highlight.withOpacity(0),
          ],
          stops: const [0.35, 0.5, 0.65],
          transform: SlidingGradientTransform(controller.value, direction),
        ).createShader(bounds),
        child: child,
      ),
    );
  }
}

/// Slides the shimmer gradient across the masked bounds; the sweep travels
/// start → end for the given text direction (right-to-left in RTL).
@visibleForTesting
class SlidingGradientTransform extends GradientTransform {
  final double percent;
  final TextDirection direction;

  const SlidingGradientTransform(this.percent, this.direction);

  @override
  Matrix4? transform(Rect bounds, {TextDirection? textDirection}) {
    final sign = direction == TextDirection.rtl ? -1.0 : 1.0;
    return Matrix4.translationValues(
      sign * bounds.width * (2 * percent - 1),
      0,
      0,
    );
  }
}

/// A rounded placeholder block in the theme's skeleton base color.
class SkeletonBox extends StatelessWidget {
  final double? width;
  final double? height;
  final BorderRadiusGeometry? borderRadius;

  const SkeletonBox({
    super.key,
    this.width,
    this.height,
    this.borderRadius,
  });

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Container(
      width: width,
      height: height,
      decoration: BoxDecoration(
        color:
            isDark ? AppColors.skeletonBaseDark : AppColors.skeletonBaseLight,
        borderRadius: borderRadius ?? BorderRadius.circular(AppRadii.image),
      ),
    );
  }
}

/// A pill-shaped placeholder text line; width is a fraction of the available
/// width, anchored to the reading start edge (RTL-aware).
class SkeletonLine extends StatelessWidget {
  final double height;
  final double widthFactor;

  const SkeletonLine({
    super.key,
    this.height = 12,
    this.widthFactor = 1,
  });

  @override
  Widget build(BuildContext context) {
    return Align(
      alignment: AlignmentDirectional.centerStart,
      child: FractionallySizedBox(
        widthFactor: widthFactor,
        child: SkeletonBox(
          height: height,
          borderRadius: BorderRadius.circular(height / 2),
        ),
      ),
    );
  }
}

/// Placeholder that mirrors [ListingGridCard] exactly — same surface, border,
/// shadow, 4:3 image block, and text-line rhythm — so the data swap doesn't
/// jump.
class SkeletonGridCard extends StatelessWidget {
  const SkeletonGridCard({super.key});

  @override
  Widget build(BuildContext context) {
    final brightness = Theme.of(context).brightness;
    final isDark = brightness == Brightness.dark;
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
        child: const Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            AspectRatio(
              aspectRatio: 4 / 3,
              child: SkeletonBox(borderRadius: BorderRadius.zero),
            ),
            Expanded(
              child: Padding(
                padding: EdgeInsets.symmetric(
                  horizontal: AppSpacing.sm,
                  vertical: AppSpacing.xs,
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    // Title (fontSize 15) + price (fontSize 21) + metadata.
                    SkeletonLine(height: 14, widthFactor: 0.7),
                    SizedBox(height: AppSpacing.xs),
                    SkeletonLine(height: 18, widthFactor: 0.4),
                    Spacer(),
                    SkeletonLine(height: 10, widthFactor: 0.55),
                    SizedBox(height: AppSpacing.xxs),
                    SkeletonLine(height: 10, widthFactor: 0.45),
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

/// Placeholder that mirrors the row cards ([ListingCard], inbox, saved,
/// my-listings): 94×94 leading block plus text lines on a [LiquidGlass]
/// surface.
class SkeletonListTile extends StatelessWidget {
  /// Number of text lines next to the leading block (2 or 3).
  final int lines;

  const SkeletonListTile({super.key, this.lines = 2});

  @override
  Widget build(BuildContext context) {
    return LiquidGlass(
      padding: const EdgeInsets.all(10),
      borderRadius: BorderRadius.circular(AppRadii.card),
      child: Row(
        children: [
          const SkeletonBox(width: 94, height: 94),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                const SkeletonLine(height: 14, widthFactor: 0.65),
                const SizedBox(height: AppSpacing.xs),
                const SkeletonLine(height: 16, widthFactor: 0.35),
                if (lines >= 3) ...const [
                  SizedBox(height: AppSpacing.xs),
                  SkeletonLine(height: 10, widthFactor: 0.45),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Placeholder that mirrors the inbox conversation rows: circular avatar
/// plus name and preview lines (same geometry as a two-line [ListTile]).
class SkeletonConversationTile extends StatelessWidget {
  const SkeletonConversationTile({super.key});

  @override
  Widget build(BuildContext context) {
    return const Padding(
      padding: EdgeInsetsDirectional.symmetric(
        horizontal: AppSpacing.md,
        vertical: AppSpacing.sm,
      ),
      child: Row(
        children: [
          SkeletonBox(
            width: 40,
            height: 40,
            borderRadius: BorderRadius.all(Radius.circular(20)),
          ),
          SizedBox(width: AppSpacing.md),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                SkeletonLine(height: 14, widthFactor: 0.45),
                SizedBox(height: AppSpacing.xs),
                SkeletonLine(height: 12, widthFactor: 0.7),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Placeholder that mirrors a chat bubble in the conversation screen —
/// same margin, max-width fraction, and corner radius as the real bubbles.
class SkeletonMessageBubble extends StatelessWidget {
  final bool mine;
  final double widthFactor;

  const SkeletonMessageBubble({
    super.key,
    this.mine = false,
    this.widthFactor = 0.5,
  });

  @override
  Widget build(BuildContext context) {
    // Real bubbles use physical left/right alignment; mirror that here.
    return Align(
      alignment: mine ? Alignment.centerRight : Alignment.centerLeft,
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 4),
        child: FractionallySizedBox(
          widthFactor: widthFactor,
          child: const SkeletonBox(
            height: 42,
            borderRadius: BorderRadius.all(Radius.circular(14)),
          ),
        ),
      ),
    );
  }
}

/// Placeholder that mirrors the listing detail screen: 260-high gallery
/// block, title/price/location lines, and the quick-specs card.
class SkeletonDetail extends StatelessWidget {
  /// Set false when the caller renders a real gallery above the skeleton
  /// (e.g. a Hero cover image landing while the rest is still loading).
  final bool showGallery;

  const SkeletonDetail({super.key, this.showGallery = true});

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (showGallery)
          const SkeletonBox(
            width: double.infinity,
            height: 260,
            borderRadius: BorderRadius.zero,
          ),
        const Padding(
          padding: EdgeInsetsDirectional.fromSTEB(16, 16, 16, 0),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              // Title (headlineSmall) + price (headlineMedium) + location row.
              SkeletonLine(height: 20, widthFactor: 0.65),
              SizedBox(height: AppSpacing.xs),
              SkeletonLine(height: 24, widthFactor: 0.35),
              SizedBox(height: AppSpacing.xs),
              SkeletonLine(height: 12, widthFactor: 0.45),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsetsDirectional.fromSTEB(16, 20, 16, 8),
          child: LiquidGlass(
            padding: const EdgeInsets.all(14),
            child: Column(
              children: [
                for (var i = 0; i < 4; i++)
                  Padding(
                    padding: EdgeInsets.only(
                      bottom: i == 3 ? 0 : AppSpacing.sm,
                    ),
                    child: const Row(
                      children: [
                        SkeletonBox(
                          width: 34,
                          height: 34,
                          borderRadius: BorderRadius.all(
                            Radius.circular(AppRadii.control),
                          ),
                        ),
                        SizedBox(width: AppSpacing.sm),
                        Expanded(
                          child: SkeletonLine(height: 12, widthFactor: 0.5),
                        ),
                      ],
                    ),
                  ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}
