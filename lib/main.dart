import 'package:flutter/material.dart';

import 'app/app.dart';
import 'features/paints/paint_repository.dart';
import 'features/auth/auth_controller.dart';
import 'features/auth/auth_repository.dart';
import 'features/projects/project_repository.dart';
import 'app/theme_preferences.dart';
import 'services/api_client.dart';
import 'services/secure_token_storage.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final initialTheme = await ThemePreferences.load();
  final tokenStorage = SecureTokenStorage();
  late final AuthController authController;
  final apiClient = DioApiClient(
    tokenStorage: tokenStorage,
    onSessionExpired: () => authController.sessionExpired(),
  );
  final authRepository = BackendAuthRepository(
    apiClient: apiClient,
    tokenStorage: tokenStorage,
  );
  final paintRepository = BackendPaintRepository(
    apiClient: apiClient,
    brandLogoProvider: const BackendBrandLogoProvider(),
  );
  final projectRepository = BackendProjectRepository(apiClient);
  authController = AuthController(authRepository);
  runApp(
    MiniatureApp(
      authController: authController,
      paintRepository: paintRepository,
      projectRepository: projectRepository,
      apiClient: apiClient,
      initialTheme: initialTheme,
    ),
  );
}
