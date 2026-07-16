import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/theme_controller.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  test('restores and persists the selected theme', () async {
    FlutterSecureStorage.setMockInitialValues({
      ThemeController.storageKey: 'light',
    });
    const storage = FlutterSecureStorage();
    final controller = ThemeController(storage: storage);

    await controller.initialize();

    expect(controller.themeMode, ThemeMode.light);
    expect(controller.isDark, isFalse);

    await controller.toggleTheme();

    expect(controller.themeMode, ThemeMode.dark);
    expect(controller.isDark, isTrue);
    expect(
      await storage.read(key: ThemeController.storageKey),
      'dark',
    );

    controller.dispose();
  });
}
