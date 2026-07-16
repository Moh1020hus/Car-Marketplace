import 'package:flutter/material.dart';

class AppColors {
  static const ink = Color(0xFF080B14);
  static const midnight = Color(0xFF111827);
  static const blue = Color(0xFF74A7FF);
  static const cyan = Color(0xFF59E1E6);
  static const violet = Color(0xFFA78BFA);
  static const amber = Color(0xFFFFB340);
  static const feedCardDark = Color(0xFF1B2130);
  static const feedCardLight = Color(0xFFFFFFFF);
  static const feedCardBorderDark = Color(0xFF2A3346);
  static const feedMetadata = Color(0xFF98A2B8);
}

class AppSpacing {
  static const xxs = 4.0;
  static const xs = 8.0;
  static const sm = 12.0;
  static const md = 16.0;
  static const lg = 20.0;
  static const xl = 24.0;
}

class AppRadii {
  static const card = 22.0;
  static const image = 18.0;
}

class AppShadows {
  static List<BoxShadow> feedCard(Brightness brightness) => [
        BoxShadow(
          color: Colors.black.withOpacity(
            brightness == Brightness.dark ? 0.34 : 0.12,
          ),
          blurRadius: 24,
          offset: const Offset(0, 12),
        ),
      ];
}

class AppTheme {
  static ThemeData light = _build(Brightness.light);
  static ThemeData dark = _build(Brightness.dark);

  static ThemeData _build(Brightness brightness) {
    final scheme = ColorScheme.fromSeed(
      seedColor: AppColors.blue,
      brightness: brightness,
      secondary: AppColors.cyan,
    ).copyWith(
      primary: AppColors.blue,
      secondary: AppColors.cyan,
      tertiary: AppColors.violet,
      surface: brightness == Brightness.dark
          ? AppColors.midnight
          : const Color(0xFFF7FAFF),
    );
    return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor: scheme.surface,
      canvasColor: Colors.transparent,
      splashFactory: InkSparkle.splashFactory,
      textTheme: ThemeData(brightness: brightness).textTheme.copyWith(
            headlineSmall: TextStyle(
              color: scheme.onSurface,
              fontSize: 24,
              fontWeight: FontWeight.w700,
            ),
            titleLarge: TextStyle(
              color: scheme.onSurface,
              fontSize: 20,
              fontWeight: FontWeight.w700,
            ),
            titleMedium: TextStyle(
              color: scheme.onSurface,
              fontSize: 16,
              fontWeight: FontWeight.w600,
            ),
          ),
      appBarTheme: AppBarTheme(
        backgroundColor: Colors.transparent,
        foregroundColor: scheme.onSurface,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        titleTextStyle: TextStyle(
          color: scheme.onSurface,
          fontSize: 23,
          fontWeight: FontWeight.w700,
        ),
      ),
      cardTheme: CardTheme(
        elevation: 0,
        color: Colors.white.withOpacity(
          brightness == Brightness.dark ? 0.10 : 0.62,
        ),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(22),
          side: BorderSide(
            color: Colors.white.withOpacity(
              brightness == Brightness.dark ? 0.12 : 0.72,
            ),
          ),
        ),
        margin: EdgeInsets.zero,
      ),
      chipTheme: ChipThemeData(
        backgroundColor: Colors.white.withOpacity(
          brightness == Brightness.dark ? 0.09 : 0.54,
        ),
        selectedColor: AppColors.blue.withOpacity(0.24),
        side: BorderSide(
          color: Colors.white.withOpacity(
            brightness == Brightness.dark ? 0.12 : 0.66,
          ),
        ),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
        ),
        padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 5),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: Colors.transparent,
        indicatorColor: AppColors.blue.withOpacity(0.22),
        elevation: 0,
        height: 68,
        labelTextStyle: WidgetStateProperty.resolveWith((states) {
          return TextStyle(
            color: states.contains(WidgetState.selected)
                ? scheme.onSurface
                : scheme.onSurface.withOpacity(0.62),
            fontWeight: states.contains(WidgetState.selected)
                ? FontWeight.w700
                : FontWeight.w500,
            fontSize: 11,
          );
        }),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: Colors.white.withOpacity(
          brightness == Brightness.dark ? 0.09 : 0.58,
        ),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(18),
          borderSide: BorderSide(
            color: Colors.white.withOpacity(
              brightness == Brightness.dark ? 0.12 : 0.72,
            ),
          ),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(18),
          borderSide: BorderSide(
            color: Colors.white.withOpacity(
              brightness == Brightness.dark ? 0.12 : 0.72,
            ),
          ),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(18),
          borderSide: const BorderSide(color: AppColors.blue, width: 1.4),
        ),
        contentPadding:
            const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: AppColors.blue,
          foregroundColor: Colors.white,
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 15),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(18),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w700),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: scheme.onSurface,
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 15),
          side: BorderSide(
            color: Colors.white.withOpacity(
              brightness == Brightness.dark ? 0.24 : 0.86,
            ),
          ),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(18),
          ),
        ),
      ),
      sliderTheme: SliderThemeData(
        activeTrackColor: AppColors.blue,
        inactiveTrackColor: AppColors.blue.withOpacity(0.18),
        thumbColor: Colors.white,
        overlayColor: AppColors.blue.withOpacity(0.16),
      ),
      dividerTheme: DividerThemeData(
        color: Colors.white.withOpacity(
          brightness == Brightness.dark ? 0.10 : 0.56,
        ),
      ),
    );
  }
}
