import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'screens/home_shell.dart';
import 'theme.dart';
import 'theme_controller.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await ThemeController.instance.initialize();
  runApp(const SouqSayaratApp());
}

class SouqSayaratApp extends StatelessWidget {
  const SouqSayaratApp({super.key});

  @override
  Widget build(BuildContext context) {
    final themeController = ThemeController.instance;
    return ListenableBuilder(
      listenable: themeController,
      builder: (context, _) => MaterialApp(
        title: 'سوق سيارات',
        locale: const Locale('ar'),
        supportedLocales: const [Locale('ar')],
        localizationsDelegates: const [
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        theme: AppTheme.light,
        darkTheme: AppTheme.dark,
        themeMode: themeController.themeMode,
        themeAnimationDuration: const Duration(milliseconds: 360),
        themeAnimationCurve: Curves.easeInOutCubic,
        home: HomeShell(
          themeMode: themeController.themeMode,
          onToggleTheme: themeController.toggleTheme,
        ),
      ),
    );
  }
}
