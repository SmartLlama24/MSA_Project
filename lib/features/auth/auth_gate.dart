import 'package:flutter/material.dart';

import '../../app/app_theme.dart';
import '../../app/app_navigation.dart';
import '../paints/paint_repository.dart';
import '../projects/project_repository.dart';
import '../../services/api_client.dart';
import 'auth_controller.dart';
import 'auth_screen.dart';

class AuthGate extends StatelessWidget {
  const AuthGate({
    super.key,
    required this.authController,
    required this.paintRepository,
    required this.projectRepository,
    required this.apiClient,
    required this.selectedTheme,
    required this.onThemeChanged,
  });

  final AuthController authController;
  final PaintRepository paintRepository;
  final ProjectRepository projectRepository;
  final ApiClient apiClient;
  final PaintbenchTheme selectedTheme;
  final Future<void> Function(PaintbenchTheme theme) onThemeChanged;

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: authController,
      builder: (context, _) => switch (authController.status) {
        AuthStatus.initializing => Scaffold(
          body: Center(
            child: CircularProgressIndicator(
              color: context.appPalette.accent,
            ),
          ),
        ),
        AuthStatus.unauthenticated => AuthScreen(
          authService: authController,
        ),
        AuthStatus.authenticated => authController.user == null
            ? _sessionUnavailable(context)
            : AppNavigation(
                email: authController.user!.email,
                onLogout: authController.signOut,
                paintRepository: paintRepository,
                projectRepository: projectRepository,
                apiClient: apiClient,
                selectedTheme: selectedTheme,
                onThemeChanged: onThemeChanged,
              ),
        AuthStatus.unavailable => _sessionUnavailable(context),
      },
    );
  }

  Widget _sessionUnavailable(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: Padding(
            padding: const EdgeInsets.all(24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Icon(Icons.cloud_off_outlined, size: 40),
                const SizedBox(height: 16),
                Text(
                  'Could not verify your saved session. Check your connection '
                  'and try again.',
                  textAlign: TextAlign.center,
                  style: Theme.of(context).textTheme.bodyLarge,
                ),
                const SizedBox(height: 20),
                FilledButton(
                  onPressed: authController.initialize,
                  child: const Text('Retry'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
