import 'dart:ui';

import 'package:flutter/material.dart';

import '../theme.dart';

class LiquidBackground extends StatelessWidget {
  final Widget child;

  const LiquidBackground({super.key, required this.child});

  @override
  Widget build(BuildContext context) {
    return ColoredBox(
      color: Theme.of(context).scaffoldBackgroundColor,
      child: child,
    );
  }
}

/// The recurring glass recipes. `surface` is the default frosted card;
/// `panel` is the tinted, lower-opacity recessed panel used for the search
/// filters and the detail quick-specs — captured here so those two screens
/// stop hand-tuning tint/opacity/blur and every panel looks identical.
enum _GlassRecipe { surface, panel }

class LiquidGlass extends StatelessWidget {
  final Widget child;
  final EdgeInsetsGeometry padding;
  final BorderRadius borderRadius;
  final double blur;
  final double? opacity;
  final Color? tint;
  final Color? borderColor;
  final double borderWidth;
  final VoidCallback? onTap;
  final _GlassRecipe _recipe;

  const LiquidGlass({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(16),
    this.borderRadius = const BorderRadius.all(
      Radius.circular(AppRadii.card),
    ),
    this.blur = 18,
    this.opacity,
    this.tint,
    this.borderColor,
    this.borderWidth = 0.6,
    this.onTap,
  }) : _recipe = _GlassRecipe.surface;

  /// A recessed, tinted panel (search filters, quick-specs). The brightness-
  /// aware tint/opacity/blur/border are baked in; callers only supply layout.
  const LiquidGlass.panel({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(16),
    this.borderRadius = const BorderRadius.all(
      Radius.circular(AppRadii.card),
    ),
    this.onTap,
  })  : _recipe = _GlassRecipe.panel,
        blur = 16,
        opacity = null,
        tint = null,
        borderColor = null,
        borderWidth = 1;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final isPanel = _recipe == _GlassRecipe.panel;
    final baseColor = tint ??
        (isPanel
            ? (isDark ? Colors.white : AppColors.linen)
            : (isDark ? AppColors.surface : Colors.white));
    final baseOpacity = opacity ??
        (isPanel
            ? (isDark ? 0.04 : 0.72)
            : (isDark ? 0.62 : 0.86));
    final effectiveBorderColor = borderColor ??
        (isPanel
            ? (isDark
                ? Colors.white.withOpacity(0.08)
                : AppColors.charcoal.withOpacity(0.08))
            : (isDark
                ? Colors.white.withOpacity(0.08)
                : Colors.black.withOpacity(0.08)));
    final content = Padding(padding: padding, child: child);

    return ClipRRect(
      borderRadius: borderRadius,
      child: BackdropFilter(
        filter: ImageFilter.blur(sigmaX: blur, sigmaY: blur),
        child: DecoratedBox(
          decoration: BoxDecoration(
            color: baseColor.withOpacity(baseOpacity),
            borderRadius: borderRadius,
            border: Border.all(
              color: effectiveBorderColor,
              width: borderWidth,
            ),
          ),
          child: Material(
            color: Colors.transparent,
            child: onTap == null
                ? content
                : InkWell(
                    onTap: onTap,
                    borderRadius: borderRadius,
                    child: content,
                  ),
          ),
        ),
      ),
    );
  }
}

class LiquidIconBadge extends StatelessWidget {
  final IconData icon;
  final double size;

  const LiquidIconBadge({
    super.key,
    required this.icon,
    this.size = 58,
  });

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final isDark = theme.brightness == Brightness.dark;
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: isDark ? AppColors.surfaceElevated : AppColors.linen,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
          color: theme.colorScheme.outline.withOpacity(0.72),
          width: 0.7,
        ),
      ),
      child: Icon(icon, color: AppColors.champagne, size: size * 0.43),
    );
  }
}

