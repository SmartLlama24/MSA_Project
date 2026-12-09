import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

enum PaintbenchTheme { darkGold, warmWhite, whiteGreen, lightRed }

extension PaintbenchThemeDetails on PaintbenchTheme {
  String get label => switch (this) {
    PaintbenchTheme.darkGold => 'Warpaint',
    PaintbenchTheme.warmWhite => 'Warm White',
    PaintbenchTheme.whiteGreen => 'White & Green',
    PaintbenchTheme.lightRed => 'Light & Red',
  };

  String get description => switch (this) {
    PaintbenchTheme.darkGold => 'Charcoal, helmet white, paint red and yellow',
    PaintbenchTheme.warmWhite => 'Warm, premium workbench neutrals',
    PaintbenchTheme.whiteGreen => 'Fresh, clean hobby workspace',
    PaintbenchTheme.lightRed => 'A tabletop-inspired palette',
  };

  AppPalette get palette => switch (this) {
    PaintbenchTheme.darkGold => AppTheme.darkPalette,
    PaintbenchTheme.warmWhite => AppTheme.warmWhitePalette,
    PaintbenchTheme.whiteGreen => AppTheme.whiteGreenPalette,
    PaintbenchTheme.lightRed => AppTheme.lightRedPalette,
  };
}

@immutable
class AppPalette extends ThemeExtension<AppPalette> {
  const AppPalette({
    required this.background,
    required this.surface,
    required this.elevatedSurface,
    required this.accent,
    required this.interactiveAccent,
    required this.secondaryAccent,
    required this.primaryText,
    required this.mutedText,
    required this.disabledText,
    required this.border,
    required this.onAccent,
    required this.success,
    required this.error,
  });

  final Color background;
  final Color surface;
  final Color elevatedSurface;
  final Color accent;
  final Color interactiveAccent;
  final Color secondaryAccent;
  final Color primaryText;
  final Color mutedText;
  final Color disabledText;
  final Color border;
  final Color onAccent;
  final Color success;
  final Color error;

  @override
  AppPalette copyWith({
    Color? background,
    Color? surface,
    Color? elevatedSurface,
    Color? accent,
    Color? interactiveAccent,
    Color? secondaryAccent,
    Color? primaryText,
    Color? mutedText,
    Color? disabledText,
    Color? border,
    Color? onAccent,
    Color? success,
    Color? error,
  }) => AppPalette(
    background: background ?? this.background,
    surface: surface ?? this.surface,
    elevatedSurface: elevatedSurface ?? this.elevatedSurface,
    accent: accent ?? this.accent,
    interactiveAccent: interactiveAccent ?? this.interactiveAccent,
    secondaryAccent: secondaryAccent ?? this.secondaryAccent,
    primaryText: primaryText ?? this.primaryText,
    mutedText: mutedText ?? this.mutedText,
    disabledText: disabledText ?? this.disabledText,
    border: border ?? this.border,
    onAccent: onAccent ?? this.onAccent,
    success: success ?? this.success,
    error: error ?? this.error,
  );

  @override
  AppPalette lerp(ThemeExtension<AppPalette>? other, double t) {
    if (other is! AppPalette) return this;
    return AppPalette(
      background: Color.lerp(background, other.background, t)!,
      surface: Color.lerp(surface, other.surface, t)!,
      elevatedSurface: Color.lerp(elevatedSurface, other.elevatedSurface, t)!,
      accent: Color.lerp(accent, other.accent, t)!,
      interactiveAccent: Color.lerp(
        interactiveAccent,
        other.interactiveAccent,
        t,
      )!,
      secondaryAccent: Color.lerp(secondaryAccent, other.secondaryAccent, t)!,
      primaryText: Color.lerp(primaryText, other.primaryText, t)!,
      mutedText: Color.lerp(mutedText, other.mutedText, t)!,
      disabledText: Color.lerp(disabledText, other.disabledText, t)!,
      border: Color.lerp(border, other.border, t)!,
      onAccent: Color.lerp(onAccent, other.onAccent, t)!,
      success: Color.lerp(success, other.success, t)!,
      error: Color.lerp(error, other.error, t)!,
    );
  }
}

extension AppPaletteContext on BuildContext {
  AppPalette get appPalette => Theme.of(this).extension<AppPalette>()!;

  bool get isDarkTheme => Theme.of(this).brightness == Brightness.dark;

  List<Color> projectArtworkColors(List<Color> fallback) =>
      isDarkTheme ? [appPalette.surface, appPalette.elevatedSurface] : fallback;

  Color get photoViewerBackground =>
      isDarkTheme ? appPalette.background : Colors.black;
}

abstract final class AppTheme {
  static const background = Color(0xFF171719);
  static const surface = Color(0xFF242427);
  static const elevatedSurface = Color(0xFF2E2E32);
  static const accent = Color(0xFFC62828);
  static const interactiveAccent = Color(0xFFE53935);
  static const secondaryAccent = Color(0xFFF5B82E);
  static const primaryText = Color(0xFFF0EFEB);
  static const mutedText = Color(0xFFB5B5B8);
  static const disabledText = Color(0xFF77777C);
  static const subtleBorder = Color(0xFF39393E);
  static const success = Color(0xFF81A982);
  static const error = Color(0xFFFF6B6B);

  static const space1 = 4.0;
  static const space2 = 8.0;
  static const space3 = 12.0;
  static const space4 = 16.0;
  static const space5 = 20.0;
  static const space6 = 24.0;
  static const space7 = 32.0;

  static const darkPalette = AppPalette(
    background: background,
    surface: surface,
    elevatedSurface: elevatedSurface,
    accent: accent,
    interactiveAccent: interactiveAccent,
    secondaryAccent: secondaryAccent,
    primaryText: primaryText,
    mutedText: mutedText,
    disabledText: disabledText,
    border: subtleBorder,
    onAccent: primaryText,
    success: success,
    error: error,
  );

  static const warmWhitePalette = AppPalette(
    background: Color(0xFFF1F0EC),
    surface: Color(0xFFFFFFFF),
    elevatedSurface: Color(0xFFE8E6E2),
    accent: Color(0xFF82725D),
    interactiveAccent: Color(0xFF82725D),
    secondaryAccent: Color(0xFFFFD54F),
    primaryText: Color(0xFF252525),
    mutedText: Color(0xFF777777),
    disabledText: Color(0xFF777777),
    border: Color(0xFFD6D3CC),
    onAccent: Color(0xFFFFFFFF),
    success: Color(0xFF70C98B),
    error: Color(0xFFFF6B6B),
  );

  static const whiteGreenPalette = AppPalette(
    background: Color(0xFFF7F8F7),
    surface: Color(0xFFFFFFFF),
    elevatedSurface: Color(0xFFE8EFE8),
    accent: Color(0xFF527452),
    interactiveAccent: Color(0xFF527452),
    secondaryAccent: Color(0xFFFFD54F),
    primaryText: Color(0xFF202420),
    mutedText: Color(0xFF777777),
    disabledText: Color(0xFF777777),
    border: Color(0xFFE4E7E4),
    onAccent: Color(0xFFFFFFFF),
    success: Color(0xFF70C98B),
    error: Color(0xFFFF6B6B),
  );

  static const lightRedPalette = AppPalette(
    background: Color(0xFFF2F1EE),
    surface: Color(0xFFFFFFFF),
    elevatedSurface: Color(0xFFE8E1DD),
    accent: Color(0xFF8C3434),
    interactiveAccent: Color(0xFF8C3434),
    secondaryAccent: Color(0xFFFFD54F),
    primaryText: Color(0xFF292929),
    mutedText: Color(0xFF777777),
    disabledText: Color(0xFF777777),
    border: Color(0xFFD6D4D0),
    onAccent: Color(0xFFFFFFFF),
    success: Color(0xFF70C98B),
    error: Color(0xFFFF6B6B),
  );

  static ThemeData get dark => themeFor(PaintbenchTheme.darkGold);

  static ThemeData themeFor(PaintbenchTheme theme) {
    final palette = theme.palette;
    final brightness = theme == PaintbenchTheme.darkGold
        ? Brightness.dark
        : Brightness.light;
    final generatedColorScheme = ColorScheme.fromSeed(
      seedColor: palette.accent,
      brightness: brightness,
      surface: palette.surface,
    );
    final colorScheme = brightness == Brightness.dark
        ? generatedColorScheme.copyWith(
            primary: palette.accent,
            onPrimary: palette.onAccent,
            primaryContainer: const Color(0xFF641B1B),
            onPrimaryContainer: palette.primaryText,
            secondary: palette.secondaryAccent,
            onSecondary: background,
            secondaryContainer: const Color(0xFF463710),
            onSecondaryContainer: const Color(0xFFFFE6A3),
            tertiary: palette.success,
            onTertiary: background,
            error: palette.error,
            onError: const Color(0xFF2B1111),
            errorContainer: const Color(0xFF5C2326),
            onErrorContainer: const Color(0xFFFFDAD6),
            inversePrimary: palette.interactiveAccent,
            inverseSurface: palette.primaryText,
            onInverseSurface: background,
            surface: palette.surface,
            surfaceDim: background,
            surfaceBright: palette.elevatedSurface,
            surfaceContainerLowest: background,
            surfaceContainerLow: palette.surface,
            surfaceContainer: palette.surface,
            surfaceContainerHigh: palette.elevatedSurface,
            onSurface: palette.primaryText,
            surfaceContainerHighest: palette.elevatedSurface,
            onSurfaceVariant: palette.mutedText,
            outline: palette.border,
            outlineVariant: palette.border,
            surfaceTint: Colors.transparent,
          )
        : generatedColorScheme.copyWith(
            primary: palette.accent,
            onPrimary: palette.onAccent,
            secondary: palette.accent,
            onSecondary: palette.onAccent,
            surface: palette.surface,
            onSurface: palette.primaryText,
            outline: palette.border,
          );
    final borderSide = BorderSide(color: palette.border);
    final textTheme = TextTheme(
      headlineMedium: TextStyle(
        color: palette.primaryText,
        fontSize: 27,
        fontWeight: FontWeight.w700,
        letterSpacing: -0.7,
        height: 1.12,
      ),
      titleLarge: TextStyle(
        color: palette.primaryText,
        fontSize: 19,
        fontWeight: FontWeight.w700,
        letterSpacing: -0.25,
      ),
      titleMedium: TextStyle(
        color: palette.primaryText,
        fontSize: 15,
        fontWeight: FontWeight.w600,
      ),
      bodyLarge: TextStyle(
        color: palette.primaryText,
        fontSize: 14,
        height: 1.45,
      ),
      bodyMedium: TextStyle(
        color: palette.mutedText,
        fontSize: 13,
        height: 1.4,
      ),
      bodySmall: TextStyle(
        color: palette.mutedText,
        fontSize: 11,
        height: 1.35,
      ),
    );

    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      scaffoldBackgroundColor: palette.background,
      colorScheme: colorScheme,
      extensions: [palette],
      appBarTheme: AppBarTheme(
        backgroundColor: palette.background,
        foregroundColor: palette.primaryText,
        surfaceTintColor: Colors.transparent,
        systemOverlayStyle: brightness == Brightness.dark
            ? SystemUiOverlayStyle.light
            : SystemUiOverlayStyle.dark,
        titleTextStyle: TextStyle(
          color: palette.primaryText,
          fontSize: 20,
          fontWeight: FontWeight.w700,
          letterSpacing: -0.3,
        ),
      ),
      cardTheme: CardThemeData(
        color: palette.surface,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
          side: borderSide,
        ),
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: palette.surface,
        surfaceTintColor: Colors.transparent,
        titleTextStyle: textTheme.titleLarge,
        contentTextStyle: textTheme.bodyMedium,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      bottomSheetTheme: BottomSheetThemeData(
        backgroundColor: palette.surface,
        modalBackgroundColor: palette.surface,
        surfaceTintColor: Colors.transparent,
        shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.vertical(top: Radius.circular(18)),
        ),
      ),
      popupMenuTheme: PopupMenuThemeData(
        color: palette.surface,
        surfaceTintColor: Colors.transparent,
        textStyle: TextStyle(color: palette.primaryText),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(12),
          side: borderSide,
        ),
      ),
      menuTheme: brightness == Brightness.dark
          ? MenuThemeData(
              style: MenuStyle(
                backgroundColor: WidgetStatePropertyAll(palette.surface),
                surfaceTintColor: const WidgetStatePropertyAll(
                  Colors.transparent,
                ),
                side: WidgetStatePropertyAll(borderSide),
                shape: WidgetStatePropertyAll(
                  RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(12),
                  ),
                ),
              ),
            )
          : null,
      tooltipTheme: brightness == Brightness.dark
          ? TooltipThemeData(
              decoration: BoxDecoration(
                color: palette.elevatedSurface,
                borderRadius: BorderRadius.circular(8),
              ),
              textStyle: TextStyle(color: palette.primaryText),
            )
          : null,
      snackBarTheme: SnackBarThemeData(
        backgroundColor: palette.elevatedSurface,
        contentTextStyle: TextStyle(color: palette.primaryText),
        actionTextColor: brightness == Brightness.dark
            ? palette.secondaryAccent
            : null,
      ),
      dividerTheme: DividerThemeData(
        color: palette.border,
        thickness: 1,
        space: 1,
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: palette.surface,
        hintStyle: TextStyle(color: palette.mutedText),
        contentPadding: const EdgeInsets.symmetric(
          horizontal: 16,
          vertical: 14,
        ),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: borderSide,
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: borderSide,
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: BorderSide(
            color: brightness == Brightness.dark
                ? palette.interactiveAccent
                : palette.accent,
            width: brightness == Brightness.dark ? 1.5 : 1.2,
          ),
        ),
      ),
      textSelectionTheme: brightness == Brightness.dark
          ? TextSelectionThemeData(
              cursorColor: palette.interactiveAccent,
              selectionColor: palette.accent.withValues(alpha: 0.35),
              selectionHandleColor: palette.interactiveAccent,
            )
          : null,
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: palette.accent,
          foregroundColor: palette.onAccent,
          disabledBackgroundColor: brightness == Brightness.dark
              ? palette.elevatedSurface
              : null,
          disabledForegroundColor: brightness == Brightness.dark
              ? palette.disabledText
              : null,
          overlayColor: brightness == Brightness.dark
              ? palette.interactiveAccent.withValues(alpha: 0.14)
              : null,
          textStyle: const TextStyle(fontWeight: FontWeight.w700),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(10),
          ),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: palette.accent,
          disabledForegroundColor: brightness == Brightness.dark
              ? palette.disabledText
              : null,
          side: BorderSide(
            color: brightness == Brightness.dark
                ? palette.border
                : palette.accent.withValues(alpha: 0.6),
          ),
          overlayColor: brightness == Brightness.dark
              ? palette.interactiveAccent.withValues(alpha: 0.12)
              : null,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(10),
          ),
        ),
      ),
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(
          foregroundColor: palette.accent,
          disabledForegroundColor: brightness == Brightness.dark
              ? palette.disabledText
              : null,
          overlayColor: brightness == Brightness.dark
              ? palette.interactiveAccent.withValues(alpha: 0.12)
              : null,
        ),
      ),
      progressIndicatorTheme: ProgressIndicatorThemeData(
        color: palette.accent,
        linearTrackColor: brightness == Brightness.dark
            ? palette.elevatedSurface
            : null,
        circularTrackColor: brightness == Brightness.dark
            ? palette.elevatedSurface
            : null,
      ),
      checkboxTheme: brightness == Brightness.dark
          ? CheckboxThemeData(
              fillColor: WidgetStateProperty.resolveWith((states) {
                if (states.contains(WidgetState.disabled)) {
                  return palette.disabledText;
                }
                if (states.contains(WidgetState.selected)) {
                  return palette.accent;
                }
                return Colors.transparent;
              }),
              checkColor: WidgetStateProperty.all(palette.onAccent),
              side: BorderSide(color: palette.mutedText),
            )
            : null,
      radioTheme: brightness == Brightness.dark
          ? RadioThemeData(
              fillColor: WidgetStateProperty.resolveWith((states) {
                if (states.contains(WidgetState.disabled)) {
                  return palette.disabledText;
                }
                return states.contains(WidgetState.selected)
                    ? palette.accent
                    : palette.mutedText;
              }),
            )
            : null,
      switchTheme: brightness == Brightness.dark
          ? SwitchThemeData(
              thumbColor: WidgetStateProperty.resolveWith((states) {
                if (states.contains(WidgetState.disabled)) {
                  return palette.disabledText;
                }
                return states.contains(WidgetState.selected)
                    ? palette.onAccent
                    : palette.mutedText;
              }),
              trackColor: WidgetStateProperty.resolveWith((states) {
                if (states.contains(WidgetState.selected)) {
                  return palette.accent;
                }
                return palette.elevatedSurface;
              }),
            )
            : null,
      chipTheme: brightness == Brightness.dark
          ? ChipThemeData(
              backgroundColor: palette.surface,
              selectedColor: palette.accent.withValues(alpha: 0.18),
              disabledColor: palette.elevatedSurface,
              secondarySelectedColor: palette.accent.withValues(alpha: 0.18),
              labelStyle: TextStyle(color: palette.primaryText),
              secondaryLabelStyle: TextStyle(color: palette.accent),
              side: BorderSide(color: palette.border),
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(8),
              ),
            )
            : null,
      tabBarTheme: brightness == Brightness.dark
          ? TabBarThemeData(
              labelColor: palette.accent,
              unselectedLabelColor: palette.mutedText,
              indicatorColor: palette.accent,
              dividerColor: palette.border,
            )
            : null,
      floatingActionButtonTheme: brightness == Brightness.dark
          ? FloatingActionButtonThemeData(
              backgroundColor: palette.accent,
              foregroundColor: palette.onAccent,
              hoverColor: palette.interactiveAccent,
              focusColor: palette.interactiveAccent,
            )
            : null,
      iconButtonTheme: brightness == Brightness.dark
          ? IconButtonThemeData(
              style: IconButton.styleFrom(
                foregroundColor: palette.mutedText,
                disabledForegroundColor: palette.disabledText,
                hoverColor: palette.interactiveAccent.withValues(alpha: 0.12),
              ),
            )
            : null,
      listTileTheme: brightness == Brightness.dark
          ? ListTileThemeData(
              iconColor: palette.mutedText,
              textColor: palette.primaryText,
              selectedColor: palette.accent,
            )
            : null,
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: palette.surface,
        height: 68,
        indicatorColor: palette.accent.withValues(alpha: 0.16),
        labelTextStyle: WidgetStateProperty.resolveWith((states) {
          final color = states.contains(WidgetState.selected)
              ? palette.accent
              : palette.mutedText;
          return TextStyle(
            color: color,
            fontSize: 10,
            fontWeight: FontWeight.w600,
          );
        }),
        iconTheme: WidgetStateProperty.resolveWith((states) {
          final color = states.contains(WidgetState.selected)
              ? palette.accent
              : palette.mutedText;
          return IconThemeData(color: color, size: 23);
        }),
      ),
      textTheme: textTheme,
    );
  }
}
