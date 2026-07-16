import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

class ThemeController extends ChangeNotifier {
  ThemeController({FlutterSecureStorage? storage})
      : _storage = storage ?? const FlutterSecureStorage();

  static final ThemeController instance = ThemeController();
  static const storageKey = 'theme_mode';

  final FlutterSecureStorage _storage;
  ThemeMode _themeMode = ThemeMode.dark;

  ThemeMode get themeMode => _themeMode;
  bool get isDark => _themeMode == ThemeMode.dark;

  Future<void> initialize() async {
    try {
      final savedMode = await _storage.read(key: storageKey);
      _themeMode = savedMode == 'light' ? ThemeMode.light : ThemeMode.dark;
    } catch (_) {
      _themeMode = ThemeMode.dark;
    }
  }

  Future<void> toggleTheme() async {
    _themeMode = isDark ? ThemeMode.light : ThemeMode.dark;
    notifyListeners();

    try {
      await _storage.write(
        key: storageKey,
        value: isDark ? 'dark' : 'light',
      );
    } catch (_) {
      // Theme persistence is non-critical; keep the in-memory selection.
    }
  }
}
