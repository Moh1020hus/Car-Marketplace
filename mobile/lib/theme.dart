import 'package:flutter/material.dart';

class AppColors {
  static const obsidian = Color(0xFF090A0B);
  static const midnight = Color(0xFF0D0E10);
  static const surface = Color(0xFF121315);
  static const surfaceElevated = Color(0xFF18191C);
  static const titanium = Color(0xFFF2F1ED);
  static const champagne = Color(0xFFC3A66B);
  static const bronze = Color(0xFF8E7449);
  static const iceBlue = Color(0xFF68D5FF);
  static const metadata = Color(0xFF92959B);
  static const muted = Color(0xFF6F7278);
  static const hairline = Color(0xFF292B2F);
  static const danger = Color(0xFFE27171);
  static const linen = Color(0xFFECE7DC);
  static const charcoal = Color(0xFF252522);
  static const olive = Color(0xFF65704B);
  static const warmGrey = Color(0xFF777167);
  static const feedCardDark = surfaceElevated;
  static const feedCardLight = Color(0xFFF7F6F2);
  static const feedCardBorderDark = hairline;
  static const feedMetadata = metadata;

  /// Skeleton placeholders (see widgets/skeleton.dart): base is the resting
  /// bone color, highlight is the shimmer band swept across it.
  static const skeletonBaseDark = Color(0xFF1C1E21);
  static const skeletonHighlightDark = Color(0xFF26282C);
  static const skeletonBaseLight = Color(0xFFE6E1D5);
  static const skeletonHighlightLight = Color(0xFFF3EFE6);

  // Semantic status accents, tuned per theme (see [AppSemantics]). Foreground
  // accents legible on their scaffold background (>= 3:1); StatusChip derives
  // its translucent fill and border from these.
  static const successDark = Color(0xFF6FBF73);
  static const successLight = Color(0xFF2E7D32);
  static const warningDark = Color(0xFFD9B15A);
  static const warningLight = Color(0xFF8A6516);
  static const infoDark = iceBlue;
  static const infoLight = Color(0xFF0F6E87);
  static const dangerDark = danger;
  static const dangerLight = Color(0xFFC0392B);
}

/// Named text-emphasis levels and semantic status accents, resolved per
/// theme. Replaces scattered `onSurface.withOpacity(...)` literals and ad-hoc
/// `Colors.red` so emphasis and status color read the same app-wide.
@immutable
class AppSemantics extends ThemeExtension<AppSemantics> {
  final Color emphasisHigh;
  final Color emphasisMedium;
  final Color emphasisLow;
  final Color success;
  final Color warning;
  final Color info;
  final Color danger;

  const AppSemantics({
    required this.emphasisHigh,
    required this.emphasisMedium,
    required this.emphasisLow,
    required this.success,
    required this.warning,
    required this.info,
    required this.danger,
  });

  factory AppSemantics.forBrightness(Brightness brightness, Color onSurface) {
    final isDark = brightness == Brightness.dark;
    return AppSemantics(
      emphasisHigh: onSurface.withOpacity(0.87),
      emphasisMedium: onSurface.withOpacity(0.72),
      emphasisLow: onSurface.withOpacity(0.40),
      success: isDark ? AppColors.successDark : AppColors.successLight,
      warning: isDark ? AppColors.warningDark : AppColors.warningLight,
      info: isDark ? AppColors.infoDark : AppColors.infoLight,
      danger: isDark ? AppColors.dangerDark : AppColors.dangerLight,
    );
  }

  static AppSemantics of(BuildContext context) =>
      Theme.of(context).extension<AppSemantics>()!;

  @override
  AppSemantics copyWith({
    Color? emphasisHigh,
    Color? emphasisMedium,
    Color? emphasisLow,
    Color? success,
    Color? warning,
    Color? info,
    Color? danger,
  }) {
    return AppSemantics(
      emphasisHigh: emphasisHigh ?? this.emphasisHigh,
      emphasisMedium: emphasisMedium ?? this.emphasisMedium,
      emphasisLow: emphasisLow ?? this.emphasisLow,
      success: success ?? this.success,
      warning: warning ?? this.warning,
      info: info ?? this.info,
      danger: danger ?? this.danger,
    );
  }

  @override
  AppSemantics lerp(AppSemantics? other, double t) {
    if (other == null) return this;
    return AppSemantics(
      emphasisHigh: Color.lerp(emphasisHigh, other.emphasisHigh, t)!,
      emphasisMedium: Color.lerp(emphasisMedium, other.emphasisMedium, t)!,
      emphasisLow: Color.lerp(emphasisLow, other.emphasisLow, t)!,
      success: Color.lerp(success, other.success, t)!,
      warning: Color.lerp(warning, other.warning, t)!,
      info: Color.lerp(info, other.info, t)!,
      danger: Color.lerp(danger, other.danger, t)!,
    );
  }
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
  static const card = 14.0;
  static const image = 11.0;
  static const control = 9.0;
  static const badge = 7.0;
}

class AppShadows {
  static List<BoxShadow> feedCard(Brightness brightness) => [
        BoxShadow(
          color: Colors.black.withOpacity(
            brightness == Brightness.dark ? 0.20 : 0.08,
          ),
          blurRadius: 12,
          offset: const Offset(0, 6),
        ),
      ];
}

class AppTheme {
  static ThemeData light = _build(Brightness.light);
  static ThemeData dark = _build(Brightness.dark);

  static ThemeData _build(Brightness brightness) {
    final isDark = brightness == Brightness.dark;
    final background = isDark ? AppColors.obsidian : const Color(0xFFF5F4F0);
    final surface = isDark ? AppColors.surface : const Color(0xFFFCFBF8);
    final onSurface = isDark ? AppColors.titanium : AppColors.charcoal;
    final border = isDark ? AppColors.hairline : const Color(0xFFD8D4CB);
    final scheme = ColorScheme.fromSeed(
      seedColor: AppColors.champagne,
      brightness: brightness,
    ).copyWith(
      primary: isDark ? AppColors.titanium : const Color(0xFF171719),
      onPrimary: isDark ? AppColors.obsidian : Colors.white,
      secondary: AppColors.champagne,
      onSecondary: AppColors.obsidian,
      surface: background,
      onSurface: onSurface,
      outline: border,
      error: AppColors.danger,
    );
    final baseTextTheme = ThemeData(
      brightness: brightness,
      fontFamily: 'IBM Plex Sans Arabic',
    ).textTheme.apply(
          bodyColor: onSurface,
          displayColor: onSurface,
          fontFamily: 'IBM Plex Sans Arabic',
        );

    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      fontFamily: 'IBM Plex Sans Arabic',
      colorScheme: scheme,
      scaffoldBackgroundColor: background,
      canvasColor: Colors.transparent,
      splashFactory: InkRipple.splashFactory,
      textTheme: baseTextTheme.copyWith(
        headlineSmall: baseTextTheme.headlineSmall?.copyWith(
          fontSize: 25,
          fontWeight: FontWeight.w700,
          height: 1.25,
          letterSpacing: -0.2,
        ),
        titleLarge: baseTextTheme.titleLarge?.copyWith(
          fontSize: 20,
          fontWeight: FontWeight.w700,
          height: 1.25,
        ),
        titleMedium: baseTextTheme.titleMedium?.copyWith(
          fontSize: 16,
          fontWeight: FontWeight.w600,
          height: 1.35,
        ),
        titleSmall: baseTextTheme.titleSmall?.copyWith(
          fontWeight: FontWeight.w600,
        ),
        bodyMedium: baseTextTheme.bodyMedium?.copyWith(
          fontWeight: FontWeight.w400,
          height: 1.5,
        ),
        bodySmall: baseTextTheme.bodySmall?.copyWith(
          color: isDark ? AppColors.metadata : const Color(0xFF6D6B67),
          fontWeight: FontWeight.w300,
          height: 1.45,
        ),
        labelLarge: baseTextTheme.labelLarge?.copyWith(
          fontWeight: FontWeight.w600,
        ),
      ),
      iconTheme: IconThemeData(color: onSurface),
      appBarTheme: AppBarTheme(
        backgroundColor: background,
        surfaceTintColor: Colors.transparent,
        foregroundColor: onSurface,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        titleTextStyle: TextStyle(
          fontFamily: 'IBM Plex Sans Arabic',
          color: onSurface,
          fontSize: 23,
          fontWeight: FontWeight.w700,
        ),
      ),
      cardTheme: CardTheme(
        elevation: 0,
        color: surface,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(AppRadii.card),
          side: BorderSide(color: border, width: 0.6),
        ),
        margin: EdgeInsets.zero,
      ),
      chipTheme: ChipThemeData(
        backgroundColor: surface,
        selectedColor: onSurface,
        disabledColor: surface.withOpacity(0.5),
        side: BorderSide(color: border, width: 0.7),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(AppRadii.control),
        ),
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 5),
        checkmarkColor: background,
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: Colors.transparent,
        indicatorColor: Colors.transparent,
        elevation: 0,
        height: 70,
        iconTheme: WidgetStateProperty.resolveWith((states) {
          return IconThemeData(
            color: states.contains(WidgetState.selected)
                ? onSurface
                : isDark
                    ? AppColors.muted
                    : const Color(0xFF77736B),
            size: 24,
          );
        }),
        labelTextStyle: WidgetStateProperty.resolveWith((states) {
          return TextStyle(
            fontFamily: 'IBM Plex Sans Arabic',
            color: states.contains(WidgetState.selected)
                ? onSurface
                : isDark
                    ? AppColors.muted
                    : const Color(0xFF77736B),
            fontWeight: states.contains(WidgetState.selected)
                ? FontWeight.w600
                : FontWeight.w400,
            fontSize: 11,
          );
        }),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: surface,
        labelStyle: TextStyle(color: onSurface.withOpacity(0.68)),
        hintStyle: TextStyle(
          color: isDark ? AppColors.muted : const Color(0xFF85827C),
          fontWeight: FontWeight.w300,
        ),
        prefixIconColor: isDark ? AppColors.metadata : const Color(0xFF77746E),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppRadii.control),
          borderSide: BorderSide(color: border, width: 0.7),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppRadii.control),
          borderSide: BorderSide(color: border, width: 0.7),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppRadii.control),
          borderSide: BorderSide(color: onSurface, width: 1),
        ),
        contentPadding:
            const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: onSurface,
          foregroundColor: background,
          disabledBackgroundColor:
              isDark ? AppColors.surfaceElevated : const Color(0xFFE2E0DA),
          disabledForegroundColor:
              isDark ? AppColors.muted : const Color(0xFF8B8881),
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 15),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(AppRadii.control),
          ),
          textStyle: const TextStyle(
            fontFamily: 'IBM Plex Sans Arabic',
            fontWeight: FontWeight.w600,
          ),
          elevation: 0,
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: onSurface,
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 15),
          side: BorderSide(color: border, width: 0.7),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(AppRadii.control),
          ),
          textStyle: const TextStyle(
            fontFamily: 'IBM Plex Sans Arabic',
            fontWeight: FontWeight.w500,
          ),
        ),
      ),
      sliderTheme: SliderThemeData(
        trackHeight: 2,
        activeTrackColor: onSurface,
        inactiveTrackColor: border,
        thumbColor: onSurface,
        overlayColor: onSurface.withOpacity(0.08),
        thumbShape: const RoundSliderThumbShape(
          enabledThumbRadius: 6,
          elevation: 0,
          pressedElevation: 0,
        ),
        rangeThumbShape: const RoundRangeSliderThumbShape(
          enabledThumbRadius: 6,
          elevation: 0,
          pressedElevation: 0,
        ),
        overlayShape: const RoundSliderOverlayShape(overlayRadius: 14),
      ),
      dividerTheme: DividerThemeData(
        color: border,
        thickness: 0.6,
        space: 1,
      ),
      // Fade-through (zoom) for all pushes instead of the platform slide, so
      // navigation reads as one calm system; listing-detail keeps its Hero.
      pageTransitionsTheme: const PageTransitionsTheme(
        builders: {
          TargetPlatform.android: ZoomPageTransitionsBuilder(),
          TargetPlatform.iOS: ZoomPageTransitionsBuilder(),
        },
      ),
      extensions: [
        AppSemantics.forBrightness(brightness, onSurface),
      ],
    );
  }
}
