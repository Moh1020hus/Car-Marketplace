import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/skeleton.dart';

Widget _wrap({
  required ThemeData theme,
  required Widget child,
  bool disableAnimations = false,
}) {
  return MaterialApp(
    theme: theme,
    builder: (context, appChild) => MediaQuery(
      data: MediaQuery.of(context).copyWith(
        disableAnimations: disableAnimations,
      ),
      child: appChild!,
    ),
    home: Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(body: child),
    ),
  );
}

void main() {
  group('Shimmer', () {
    testWidgets('one controller drives a whole skeleton tree', (tester) async {
      await tester.pumpWidget(
        _wrap(
          theme: AppTheme.dark,
          child: Shimmer(
            child: Column(
              children: [
                for (var i = 0; i < 12; i++)
                  const Padding(
                    padding: EdgeInsets.all(2),
                    child: SkeletonBox(width: 120, height: 16),
                  ),
              ],
            ),
          ),
        ),
      );

      expect(find.byType(SkeletonBox), findsNWidgets(12));
      expect(find.byType(ShaderMask), findsOneWidget);
      // Exactly one ticker, no matter how many placeholder boxes.
      expect(tester.binding.transientCallbackCount, 1);
      await tester.pump(const Duration(milliseconds: 300));
      expect(tester.binding.transientCallbackCount, 1);
    });

    testWidgets('renders static boxes when animations are disabled',
        (tester) async {
      await tester.pumpWidget(
        _wrap(
          theme: AppTheme.dark,
          disableAnimations: true,
          child: const Shimmer(
            child: SkeletonBox(width: 120, height: 16),
          ),
        ),
      );

      expect(find.byType(SkeletonBox), findsOneWidget);
      expect(find.byType(ShaderMask), findsNothing);
      expect(tester.binding.transientCallbackCount, 0);
    });

    test('sweep direction follows text direction', () {
      const bounds = Rect.fromLTWH(0, 0, 200, 100);
      final ltr = const SlidingGradientTransform(0.75, TextDirection.ltr)
          .transform(bounds)!
          .getTranslation();
      final rtl = const SlidingGradientTransform(0.75, TextDirection.rtl)
          .transform(bounds)!
          .getTranslation();
      expect(ltr.x, 100); // sweeping toward the end edge (left → right)
      expect(rtl.x, -100); // sweeping right → left in Arabic
    });
  });

  group('SkeletonBox', () {
    testWidgets('uses theme-derived base colors in both themes',
        (tester) async {
      for (final (theme, expected) in [
        (AppTheme.dark, AppColors.skeletonBaseDark),
        (AppTheme.light, AppColors.skeletonBaseLight),
      ]) {
        await tester.pumpWidget(
          _wrap(theme: theme, child: const SkeletonBox(width: 40, height: 40)),
        );
        final container = tester.widget<Container>(
          find.descendant(
            of: find.byType(SkeletonBox),
            matching: find.byType(Container),
          ),
        );
        final decoration = container.decoration! as BoxDecoration;
        expect(decoration.color, expected);
        // Fresh tree per theme so AnimatedTheme doesn't lerp between passes.
        await tester.pumpWidget(const SizedBox.shrink());
      }
    });
  });

  group('skeleton composites', () {
    testWidgets('build in both themes under a single shimmer', (tester) async {
      for (final theme in [AppTheme.dark, AppTheme.light]) {
        await tester.pumpWidget(
          _wrap(
            theme: theme,
            child: Shimmer(
              child: ListView(
                children: const [
                  Center(
                    child: SizedBox(
                      width: 180,
                      height: 240,
                      child: SkeletonGridCard(),
                    ),
                  ),
                  SkeletonListTile(),
                  SkeletonListTile(lines: 3),
                  SkeletonDetail(),
                ],
              ),
            ),
          ),
        );

        expect(find.byType(SkeletonGridCard), findsOneWidget);
        expect(find.byType(SkeletonListTile), findsNWidgets(2));
        expect(find.byType(SkeletonDetail), findsOneWidget);
        expect(tester.binding.transientCallbackCount, 1);
        await tester.pump(const Duration(milliseconds: 200));
        expect(tester.takeException(), isNull);
        // Fresh tree per theme so AnimatedTheme doesn't lerp between passes.
        await tester.pumpWidget(const SizedBox.shrink());
      }
    });
  });
}
