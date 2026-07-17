import 'package:flutter/material.dart';

import 'liquid_glass.dart';

/// The one empty/error placeholder used by every list screen: an icon badge,
/// title, subtitle, and an optional call-to-action, centered in a
/// [LiquidGlass] card. Empty and error states share it (icon + copy swap)
/// so the app speaks with one voice.
///
/// The common case is a single CTA via [ctaLabel] + [onCta]; pass [action]
/// instead when a state needs a richer control (e.g. two stacked buttons).
class EmptyState extends StatelessWidget {
  final IconData icon;
  final String title;
  final String subtitle;
  final String? ctaLabel;
  final VoidCallback? onCta;
  final IconData? ctaIcon;

  /// Escape hatch for states that need more than a single button. Takes
  /// precedence over [ctaLabel]/[onCta].
  final Widget? action;

  const EmptyState({
    super.key,
    required this.icon,
    required this.title,
    required this.subtitle,
    this.ctaLabel,
    this.onCta,
    this.ctaIcon,
    this.action,
  });

  @override
  Widget build(BuildContext context) {
    Widget? cta = action;
    if (cta == null && ctaLabel != null) {
      cta = SizedBox(
        width: 240,
        child: FilledButton.icon(
          onPressed: onCta,
          icon: Icon(ctaIcon ?? Icons.arrow_back_rounded),
          label: Text(ctaLabel!),
        ),
      );
    }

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
                  subtitle,
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: Theme.of(context).textTheme.bodySmall?.color,
                        fontWeight: FontWeight.w300,
                        height: 1.5,
                      ),
                  textAlign: TextAlign.center,
                ),
                if (cta != null) ...[
                  const SizedBox(height: 24),
                  cta,
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
