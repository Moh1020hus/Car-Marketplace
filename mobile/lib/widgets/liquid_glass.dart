import 'dart:ui';

import 'package:flutter/material.dart';

import '../theme.dart';

class LiquidBackground extends StatelessWidget {
  final Widget child;

  const LiquidBackground({super.key, required this.child});

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Stack(
      fit: StackFit.expand,
      children: [
        DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: isDark
                  ? const [
                      Color(0xFF070A12),
                      Color(0xFF0D1424),
                      Color(0xFF111827),
                    ]
                  : const [
                      Color(0xFFF7FAFF),
                      Color(0xFFEAF1FF),
                      Color(0xFFF4F0FF),
                    ],
            ),
          ),
        ),
        const Positioned(
          top: -150,
          right: -90,
          child: _GlowOrb(
            size: 360,
            colors: [AppColors.violet, AppColors.blue],
          ),
        ),
        const Positioned(
          top: 270,
          left: -170,
          child: _GlowOrb(
            size: 390,
            colors: [AppColors.cyan, AppColors.blue],
          ),
        ),
        const Positioned(
          bottom: -190,
          right: -120,
          child: _GlowOrb(
            size: 420,
            colors: [AppColors.blue, AppColors.violet],
          ),
        ),
        child,
      ],
    );
  }
}

class _GlowOrb extends StatelessWidget {
  final double size;
  final List<Color> colors;

  const _GlowOrb({required this.size, required this.colors});

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return IgnorePointer(
      child: ImageFiltered(
        imageFilter: ImageFilter.blur(sigmaX: 58, sigmaY: 58),
        child: Container(
          width: size,
          height: size,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            gradient: RadialGradient(
              colors: [
                colors.first.withOpacity(isDark ? 0.24 : 0.32),
                colors.last.withOpacity(isDark ? 0.10 : 0.16),
                Colors.transparent,
              ],
            ),
          ),
        ),
      ),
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
  final VoidCallback? onTap;

  const LiquidGlass({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(16),
    this.borderRadius = const BorderRadius.all(Radius.circular(24)),
    this.blur = 22,
    this.opacity,
    this.tint,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final glassTint = tint ?? Colors.white;
    final baseOpacity = opacity ?? (isDark ? 0.12 : 0.66);
    final content = Padding(padding: padding, child: child);

    return ClipRRect(
      borderRadius: borderRadius,
      child: BackdropFilter(
        filter: ImageFilter.blur(sigmaX: blur, sigmaY: blur),
        child: DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: [
                glassTint.withOpacity(baseOpacity * 1.18),
                glassTint.withOpacity(baseOpacity * 0.62),
              ],
            ),
            borderRadius: borderRadius,
            border: Border.all(
              color: Colors.white.withOpacity(isDark ? 0.18 : 0.78),
            ),
            boxShadow: [
              BoxShadow(
                color: Colors.black.withOpacity(isDark ? 0.24 : 0.08),
                blurRadius: 28,
                offset: const Offset(0, 14),
              ),
              BoxShadow(
                color: Colors.white.withOpacity(isDark ? 0.04 : 0.44),
                blurRadius: 1,
                offset: const Offset(0, 1),
              ),
            ],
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
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [AppColors.cyan, AppColors.blue, AppColors.violet],
        ),
        boxShadow: [
          BoxShadow(
            color: AppColors.blue.withOpacity(0.34),
            blurRadius: 24,
            offset: const Offset(0, 10),
          ),
        ],
      ),
      child: Icon(icon, color: Colors.white, size: size * 0.46),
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
                        color: Theme.of(context)
                            .colorScheme
                            .onSurface
                            .withOpacity(0.68),
                        height: 1.45,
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
