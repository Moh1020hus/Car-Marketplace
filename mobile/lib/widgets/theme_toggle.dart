import 'dart:ui';

import 'package:flutter/material.dart';

import '../theme.dart';

class ThemeToggle extends StatelessWidget {
  const ThemeToggle({
    super.key,
    required this.isDark,
    required this.onPressed,
  });

  static const buttonKey = Key('themeToggle');

  final bool isDark;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    final label = isDark
        ? '\u0627\u0644\u062a\u0628\u062f\u064a\u0644 \u0625\u0644\u0649 \u0627\u0644\u0648\u0636\u0639 \u0627\u0644\u0641\u0627\u062a\u062d'
        : '\u0627\u0644\u062a\u0628\u062f\u064a\u0644 \u0625\u0644\u0649 \u0627\u0644\u0648\u0636\u0639 \u0627\u0644\u062f\u0627\u0643\u0646';
    final background =
        isDark ? Colors.white.withOpacity(0.05) : AppColors.linen;
    final border = isDark
        ? Colors.white.withOpacity(0.12)
        : AppColors.charcoal.withOpacity(0.07);
    final iconColor = isDark ? AppColors.titanium : AppColors.olive;

    final button = AnimatedContainer(
      duration: const Duration(milliseconds: 320),
      curve: Curves.easeInOutCubic,
      width: 44,
      height: 44,
      decoration: BoxDecoration(
        color: background,
        shape: BoxShape.circle,
        border: Border.all(color: border, width: 0.7),
        boxShadow: isDark
            ? const []
            : [
                BoxShadow(
                  color: AppColors.warmGrey.withOpacity(0.20),
                  blurRadius: 14,
                  offset: const Offset(0, 5),
                ),
              ],
      ),
      child: Material(
        color: Colors.transparent,
        child: InkWell(
          key: buttonKey,
          onTap: onPressed,
          customBorder: const CircleBorder(),
          child: Center(
            child: AnimatedSwitcher(
              duration: const Duration(milliseconds: 280),
              switchInCurve: Curves.easeOutCubic,
              switchOutCurve: Curves.easeInCubic,
              transitionBuilder: (child, animation) {
                final curved = CurvedAnimation(
                  parent: animation,
                  curve: Curves.easeOutCubic,
                );
                return FadeTransition(
                  opacity: curved,
                  child: RotationTransition(
                    turns: Tween<double>(begin: -0.10, end: 0).animate(curved),
                    child: child,
                  ),
                );
              },
              child: Icon(
                isDark ? Icons.dark_mode_outlined : Icons.light_mode_outlined,
                key: ValueKey(isDark),
                size: 22,
                color: iconColor,
              ),
            ),
          ),
        ),
      ),
    );

    return Semantics(
      button: true,
      label: label,
      child: Tooltip(
        message: label,
        child: ClipOval(
          child: isDark
              ? BackdropFilter(
                  filter: ImageFilter.blur(sigmaX: 16, sigmaY: 16),
                  child: button,
                )
              : button,
        ),
      ),
    );
  }
}
