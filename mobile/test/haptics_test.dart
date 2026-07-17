import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/haptics.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  final calls = <String>[];

  setUp(() {
    calls.clear();
    AppHaptics.enabled = true;
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(SystemChannels.platform, (call) async {
      if (call.method == 'HapticFeedback.vibrate') {
        calls.add(call.arguments as String? ?? 'default');
      }
      return null;
    });
  });

  tearDown(() {
    AppHaptics.enabled = true;
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(SystemChannels.platform, null);
  });

  test('light() and selection() fire distinct platform feedback', () async {
    await AppHaptics.light();
    await AppHaptics.selection();

    expect(calls, [
      'HapticFeedbackType.lightImpact',
      'HapticFeedbackType.selectionClick',
    ]);
  });

  test('the global kill switch silences every buzz', () async {
    AppHaptics.enabled = false;

    await AppHaptics.light();
    await AppHaptics.selection();

    expect(calls, isEmpty);
  });
}
