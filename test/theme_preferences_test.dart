import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:paint_app/app/app_theme.dart';
import 'package:paint_app/app/theme_preferences.dart';
import 'package:paint_app/data/models.dart';
import 'package:paint_app/features/paints/paint_repository.dart';
import 'package:paint_app/features/profile/profile_screen.dart';
import 'package:paint_app/features/projects/project_repository.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() {
    SharedPreferences.setMockInitialValues({});
  });

  test(
    'theme preference defaults to Warpaint and persists selections',
    () async {
      expect(await ThemePreferences.load(), PaintbenchTheme.darkGold);

      await ThemePreferences.save(PaintbenchTheme.whiteGreen);

      expect(await ThemePreferences.load(), PaintbenchTheme.whiteGreen);

      await ThemePreferences.save(PaintbenchTheme.darkGold);

      expect(await ThemePreferences.load(), PaintbenchTheme.darkGold);
    },
  );

  test('Warpaint uses the requested dark palette and semantic colors', () {
    final theme = AppTheme.themeFor(PaintbenchTheme.darkGold);
    final palette = theme.extension<AppPalette>()!;

    expect(PaintbenchTheme.darkGold.label, 'Warpaint');
    expect(theme.brightness, Brightness.dark);
    expect(palette.background, const Color(0xFF171719));
    expect(palette.surface, const Color(0xFF242427));
    expect(palette.elevatedSurface, const Color(0xFF2E2E32));
    expect(palette.accent, const Color(0xFFC62828));
    expect(palette.interactiveAccent, const Color(0xFFE53935));
    expect(palette.secondaryAccent, const Color(0xFFF5B82E));
    expect(palette.primaryText, const Color(0xFFF0EFEB));
    expect(palette.mutedText, const Color(0xFFB5B5B8));
    expect(palette.disabledText, const Color(0xFF77777C));
    expect(palette.border, const Color(0xFF39393E));
    expect(theme.colorScheme.error, const Color(0xFFFF6B6B));
    expect(theme.colorScheme.onError, const Color(0xFF2B1111));
  });

  test('each theme provides its requested palette', () {
    final warmWhite = AppTheme.themeFor(PaintbenchTheme.warmWhite);
    final whiteGreen = AppTheme.themeFor(PaintbenchTheme.whiteGreen);
    final lightRed = AppTheme.themeFor(PaintbenchTheme.lightRed);

    expect(warmWhite.scaffoldBackgroundColor, const Color(0xFFF1F0EC));
    expect(warmWhite.extension<AppPalette>()!.surface, const Color(0xFFFFFFFF));
    expect(
      warmWhite.extension<AppPalette>()!.elevatedSurface,
      const Color(0xFFE8E6E2),
    );
    expect(warmWhite.extension<AppPalette>()!.accent, const Color(0xFF82725D));
    expect(
      warmWhite.extension<AppPalette>()!.primaryText,
      const Color(0xFF252525),
    );
    expect(
      warmWhite.extension<AppPalette>()!.mutedText,
      const Color(0xFF777777),
    );
    expect(
      warmWhite.extension<AppPalette>()!.border,
      const Color(0xFFD6D3CC),
    );
    expect(whiteGreen.scaffoldBackgroundColor, const Color(0xFFF7F8F7));
    expect(whiteGreen.extension<AppPalette>()!.surface, const Color(0xFFFFFFFF));
    expect(
      whiteGreen.extension<AppPalette>()!.elevatedSurface,
      const Color(0xFFE8EFE8),
    );
    expect(whiteGreen.extension<AppPalette>()!.accent, const Color(0xFF527452));
    expect(lightRed.scaffoldBackgroundColor, const Color(0xFFF2F1EE));
    expect(lightRed.extension<AppPalette>()!.surface, const Color(0xFFFFFFFF));
    expect(
      lightRed.extension<AppPalette>()!.elevatedSurface,
      const Color(0xFFE8E1DD),
    );
    expect(lightRed.extension<AppPalette>()!.accent, const Color(0xFF8C3434));
  });

  testWidgets('Profile selection updates the app theme immediately', (
    tester,
  ) async {
    var selectedTheme = PaintbenchTheme.darkGold;
    late StateSetter updateApp;

    await tester.pumpWidget(
      StatefulBuilder(
        builder: (context, setState) {
          updateApp = setState;
          return MaterialApp(
            theme: AppTheme.themeFor(selectedTheme),
            home: Scaffold(
              body: ProfileScreen(
                email: 'painter@example.com',
                projectRepository: _EmptyProjectRepository(),
                paintRepository: _EmptyPaintRepository(),
                selectedTheme: selectedTheme,
                onLogout: () async {},
                onThemeChanged: (theme) async {
                  selectedTheme = theme;
                  updateApp(() {});
                },
              ),
            ),
          );
        },
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('White & Green'));
    await tester.pumpAndSettle();

    final app = tester.widget<MaterialApp>(find.byType(MaterialApp));
    expect(selectedTheme, PaintbenchTheme.whiteGreen);
    expect(app.theme!.scaffoldBackgroundColor, const Color(0xFFF7F8F7));
    expect(find.byIcon(Icons.check_circle), findsOneWidget);

    await tester.tap(find.text('Warpaint'));
    await tester.pumpAndSettle();

    final warpaintApp = tester.widget<MaterialApp>(find.byType(MaterialApp));
    expect(selectedTheme, PaintbenchTheme.darkGold);
    expect(warpaintApp.theme!.scaffoldBackgroundColor, const Color(0xFF171719));
    expect(
      warpaintApp.theme!.colorScheme.primary,
      const Color(0xFFC62828),
    );
  });
}

class _EmptyProjectRepository implements ProjectRepository {
  @override
  Future<List<PaintingProject>> getProjects() async => [];

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class _EmptyPaintRepository implements PaintRepository {
  @override
  Future<List<CatalogPaint>> getUserPaints({
    PaintOwnershipStatus? status,
  }) async => [];

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}
