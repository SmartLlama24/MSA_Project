import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../features/auth/auth_controller.dart';
import '../features/auth/auth_gate.dart';
import '../features/paints/paint_repository.dart';
import '../features/projects/project_repository.dart';
import '../services/api_client.dart';
import 'app_theme.dart';
import 'theme_preferences.dart';

class MiniatureApp extends StatefulWidget {
  const MiniatureApp({
    super.key,
    required this.authController,
    required this.paintRepository,
    required this.projectRepository,
    required this.apiClient,
    this.initialTheme = PaintbenchTheme.darkGold,
  });

  final AuthController authController;
  final PaintRepository paintRepository;
  final ProjectRepository projectRepository;
  final ApiClient apiClient;
  final PaintbenchTheme initialTheme;

  @override
  State<MiniatureApp> createState() => _MiniatureAppState();
}

class _MiniatureAppState extends State<MiniatureApp> {
  late PaintbenchTheme _selectedTheme = widget.initialTheme;

  @override
  void initState() {
    super.initState();
    unawaited(widget.authController.initialize());
  }

  @override
  void dispose() {
    widget.authController.dispose();
    super.dispose();
  }

  Future<void> _changeTheme(PaintbenchTheme theme) async {
    if (theme == _selectedTheme) return;
    final previousTheme = _selectedTheme;
    setState(() => _selectedTheme = theme);
    try {
      await ThemePreferences.save(theme);
    } catch (_) {
      if (mounted) setState(() => _selectedTheme = previousTheme);
      rethrow;
    }
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Paintbench',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.themeFor(_selectedTheme),
      builder: (context, child) {
        final isDark = _selectedTheme == PaintbenchTheme.darkGold;
        final palette = _selectedTheme.palette;
        return AnnotatedRegion<SystemUiOverlayStyle>(
          value: SystemUiOverlayStyle(
            statusBarColor: Colors.transparent,
            statusBarIconBrightness: isDark
                ? Brightness.light
                : Brightness.dark,
            systemNavigationBarColor: palette.background,
            systemNavigationBarIconBrightness: isDark
                ? Brightness.light
                : Brightness.dark,
            systemNavigationBarDividerColor: palette.border,
          ),
          child: child ?? const SizedBox.shrink(),
        );
      },
      home: AuthGate(
        authController: widget.authController,
        paintRepository: widget.paintRepository,
        projectRepository: widget.projectRepository,
        apiClient: widget.apiClient,
        selectedTheme: _selectedTheme,
        onThemeChanged: _changeTheme,
      ),
    );
  }
}
