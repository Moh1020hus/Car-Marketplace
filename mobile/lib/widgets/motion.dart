import 'dart:async';

import 'package:flutter/material.dart';

import '../theme.dart';

/// A favorite heart that bounces (1 → 1.25 → 1) and cross-fades icon + color
/// whenever [saved] flips. Honors reduce-motion by skipping the bounce.
class AnimatedSaveIcon extends StatefulWidget {
  final bool saved;
  final double size;

  const AnimatedSaveIcon({super.key, required this.saved, this.size = 24});

  @override
  State<AnimatedSaveIcon> createState() => _AnimatedSaveIconState();
}

class _AnimatedSaveIconState extends State<AnimatedSaveIcon>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 260),
    value: 1,
  );

  late final Animation<double> _scale = TweenSequence<double>([
    TweenSequenceItem(tween: Tween(begin: 1.0, end: 1.25), weight: 1),
    TweenSequenceItem(tween: Tween(begin: 1.25, end: 1.0), weight: 1),
  ]).animate(CurvedAnimation(parent: _controller, curve: Curves.easeOutCubic));

  @override
  void didUpdateWidget(AnimatedSaveIcon oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.saved != widget.saved &&
        !MediaQuery.disableAnimationsOf(context)) {
      _controller.forward(from: 0);
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final color = widget.saved ? AppSemantics.of(context).danger : null;
    return ScaleTransition(
      scale: _scale,
      child: AnimatedSwitcher(
        duration: const Duration(milliseconds: 200),
        transitionBuilder: (child, animation) =>
            FadeTransition(opacity: animation, child: child),
        child: Icon(
          widget.saved ? Icons.favorite : Icons.favorite_border,
          key: ValueKey(widget.saved),
          size: widget.size,
          color: color,
        ),
      ),
    );
  }
}

/// Plays a one-shot staggered fade + rise for a child, delayed by its
/// position so a grid "cascades" in. Delay is capped so long lists don't
/// wait. A no-op (renders the child immediately) when [animate] is false or
/// reduce-motion is set.
class StaggeredEntrance extends StatefulWidget {
  final int index;
  final bool animate;
  final Widget child;

  const StaggeredEntrance({
    super.key,
    required this.index,
    required this.child,
    this.animate = true,
  });

  @override
  State<StaggeredEntrance> createState() => _StaggeredEntranceState();
}

class _StaggeredEntranceState extends State<StaggeredEntrance>
    with SingleTickerProviderStateMixin {
  // Created eagerly (not lazily) so dispose can always dispose it, even in the
  // no-op path where build never touches it.
  late final AnimationController _controller;
  Timer? _startTimer;

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 320),
    );
    if (!widget.animate) {
      _controller.value = 1;
      return;
    }
    // 30 ms per card, capped at 8 slots (~240 ms) so late cards don't lag.
    final delaySlots = widget.index.clamp(0, 7);
    _startTimer = Timer(
      Duration(milliseconds: delaySlots * 30),
      () {
        if (mounted) _controller.forward();
      },
    );
  }

  @override
  void dispose() {
    _startTimer?.cancel();
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (!widget.animate || MediaQuery.disableAnimationsOf(context)) {
      return widget.child;
    }
    final curved =
        CurvedAnimation(parent: _controller, curve: Curves.easeOutCubic);
    return FadeTransition(
      opacity: curved,
      child: AnimatedBuilder(
        animation: curved,
        builder: (context, child) => Transform.translate(
          offset: Offset(0, 12 * (1 - curved.value)),
          child: child,
        ),
        child: widget.child,
      ),
    );
  }
}
