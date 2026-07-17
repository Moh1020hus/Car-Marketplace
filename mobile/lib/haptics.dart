import 'package:flutter/services.dart';

/// One-liner haptics with an app-wide kill switch.
///
/// Call sites stay terse (`AppHaptics.light()`), and every buzz can be
/// silenced globally — set [enabled] to false from a settings toggle, or in
/// tests, without touching individual call sites.
abstract final class AppHaptics {
  /// When false, every method below is a no-op.
  static bool enabled = true;

  /// Confirming a discrete action: save-heart, submit, message send, boost,
  /// pull-to-refresh trigger.
  static Future<void> light() =>
      enabled ? HapticFeedback.lightImpact() : Future<void>.value();

  /// Moving through options: filter chip toggles, segmented selections.
  static Future<void> selection() =>
      enabled ? HapticFeedback.selectionClick() : Future<void>.value();
}
