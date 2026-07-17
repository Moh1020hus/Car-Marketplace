import 'package:flutter/material.dart';

import '../theme.dart';

/// Semantic tone for a [StatusChip], mapped to an [AppSemantics] accent.
enum StatusTone { neutral, success, warning, info, danger }

/// One compact status pill used everywhere a listing status, boost badge, or
/// subscription tier is shown. Foreground is the semantic accent; fill and
/// border are derived from it so every status chip looks identical.
class StatusChip extends StatelessWidget {
  final String label;
  final StatusTone tone;
  final IconData? icon;

  const StatusChip({
    super.key,
    required this.label,
    this.tone = StatusTone.neutral,
    this.icon,
  });

  @override
  Widget build(BuildContext context) {
    final semantics = AppSemantics.of(context);
    final accent = switch (tone) {
      StatusTone.neutral => semantics.emphasisMedium,
      StatusTone.success => semantics.success,
      StatusTone.warning => semantics.warning,
      StatusTone.info => semantics.info,
      StatusTone.danger => semantics.danger,
    };
    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.xs,
        vertical: 3,
      ),
      decoration: BoxDecoration(
        color: accent.withOpacity(0.13),
        borderRadius: BorderRadius.circular(AppRadii.badge),
        border: Border.all(color: accent.withOpacity(0.45), width: 0.7),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (icon != null) ...[
            Icon(icon, size: 13, color: accent),
            const SizedBox(width: 4),
          ],
          Text(
            label,
            style: TextStyle(
              color: accent,
              fontSize: 11,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}
