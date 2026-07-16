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
  });

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final baseColor = tint ?? (isDark ? AppColors.surface : Colors.white);
    final baseOpacity = opacity ?? (isDark ? 0.62 : 0.86);
    final effectiveBorderColor = borderColor ??
        (isDark
            ? Colors.white.withOpacity(0.08)
            : Colors.black.withOpacity(0.08));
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

class LiquidEmptyState extends StatelessWidget {
  final IconData icon;
  final String title;
  final String message;
  final Widget? action;

  const LiquidEmptyState({
    super.key,
    required this.icon,
    required this.title,
    required this.message,
    this.action,
  });

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 110),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 460),
          child: LiquidGlass(
            padding: const EdgeInsets.symmetric(horizontal: 30, vertical: 34),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                LiquidIconBadge(icon: icon),
                const SizedBox(height: 22),
                Text(
                  title,
                  style: Theme.of(context).textTheme.headlineSmall,
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: 10),
                Text(
                  message,
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: Theme.of(context).textTheme.bodySmall?.color,
                        fontWeight: FontWeight.w300,
                        height: 1.5,
                      ),
                  textAlign: TextAlign.center,
                ),
                if (action != null) ...[
                  const SizedBox(height: 24),
                  action!,
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
