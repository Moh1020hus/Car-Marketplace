import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme.dart';
import 'package:souq_sayarat/widgets/motion.dart';

Widget _wrap(Widget child, {bool disableAnimations = false}) => MaterialApp(
      theme: AppTheme.dark,
      builder: (context, appChild) => MediaQuery(
        data: MediaQuery.of(context)
            .copyWith(disableAnimations: disableAnimations),
        child: appChild!,
      ),
      home: Scaffold(body: Center(child: child)),
    );

void main() {
  group('AnimatedSaveIcon', () {
    testWidgets('cross-fades the icon and tints when saved flips',
        (tester) async {
      await tester.pumpWidget(_wrap(const AnimatedSaveIcon(saved: false)));
      expect(find.byIcon(Icons.favorite_border), findsOneWidget);

      await tester.pumpWidget(_wrap(const AnimatedSaveIcon(saved: true)));
      await tester.pump(const Duration(milliseconds: 300));

      expect(find.byIcon(Icons.favorite), findsOneWidget);
      final icon = tester.widget<Icon>(find.byIcon(Icons.favorite));
      expect(icon.color, AppTheme.dark.extension<AppSemantics>()!.danger);
    });

    testWidgets('does not leave a ticker running after a bounce',
        (tester) async {
      await tester.pumpWidget(_wrap(const AnimatedSaveIcon(saved: false)));
      await tester.pumpWidget(_wrap(const AnimatedSaveIcon(saved: true)));
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
    });
  });

  group('StaggeredEntrance', () {
    testWidgets('fades a child in and settles without pending timers',
        (tester) async {
      await tester.pumpWidget(_wrap(
        const StaggeredEntrance(
          index: 3,
          child: SizedBox(width: 40, height: 40),
        ),
      ));

      // Child is in the tree immediately (just transparent) so layout is
      // stable even before the entrance plays.
      expect(find.byType(SizedBox), findsWidgets);
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
    });

    testWidgets('is a no-op when animations are disabled', (tester) async {
      await tester.pumpWidget(_wrap(
        const StaggeredEntrance(
          index: 5,
          child: Text('immediate'),
        ),
        disableAnimations: true,
      ));

      // No fade wrapper: the child renders at full opacity right away.
      expect(find.byType(FadeTransition), findsNothing);
      expect(find.text('immediate'), findsOneWidget);
    });
  });
}
