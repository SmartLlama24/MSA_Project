// ignore_for_file: prefer_initializing_formals

import '../../services/api_client.dart';
import '../../services/secure_token_storage.dart';
import 'auth_models.dart';

abstract interface class AuthRepository {
  Future<AuthUser> register({
    required String email,
    required String password,
  });

  Future<AuthUser> login({required String email, required String password});

  Future<void> logout();

  Future<AuthUser> getCurrentUser();

  Future<AuthUser?> restoreSession();
}

class BackendAuthRepository implements AuthRepository {
  const BackendAuthRepository({
    required ApiClient apiClient,
    required TokenStorage tokenStorage,
  }) : _apiClient = apiClient,
       _tokenStorage = tokenStorage;

  final ApiClient _apiClient;
  final TokenStorage _tokenStorage;

  @override
  Future<AuthUser> register({
    required String email,
    required String password,
  }) async {
    final response = await _apiClient.postJson(
      '/api/auth/register',
      body: {'email': email, 'password': password},
    );
    return _saveSession(response);
  }

  @override
  Future<AuthUser> login({
    required String email,
    required String password,
  }) async {
    final response = await _apiClient.postJson(
      '/api/auth/login',
      body: {'email': email, 'password': password},
    );
    return _saveSession(response);
  }

  @override
  Future<AuthUser> getCurrentUser() async {
    final response = await _apiClient.getJson(
      '/api/user/me',
      authenticated: true,
    );
    return _parseUser(response);
  }

  @override
  Future<AuthUser?> restoreSession() async {
    final accessToken = await _tokenStorage.readAccessToken();
    final refreshToken = await _tokenStorage.readRefreshToken();
    if ((accessToken == null || accessToken.isEmpty) &&
        (refreshToken == null || refreshToken.isEmpty)) {
      return null;
    }

    try {
      return await getCurrentUser();
    } on ApiException catch (error) {
      if (error.statusCode == 401) {
        await _tokenStorage.deleteTokens();
        return null;
      }
      rethrow;
    }
  }

  @override
  Future<void> logout() async {
    try {
      final refreshToken = await _tokenStorage.readRefreshToken();
      if (refreshToken != null && refreshToken.isNotEmpty) {
        await _apiClient.postJson(
          '/api/auth/logout',
          body: {'refreshToken': refreshToken},
        );
      }
    } finally {
      await _tokenStorage.deleteTokens();
    }
  }

  Future<AuthUser> _saveSession(Map<String, dynamic> response) async {
    final session = _parseSession(response);
    await _tokenStorage.writeTokens(
      accessToken: session.accessToken,
      refreshToken: session.refreshToken,
    );
    return session.user;
  }

  AuthSession _parseSession(Map<String, dynamic> response) {
    try {
      return AuthSession.fromJson(response);
    } on FormatException {
      throw const ApiException(message: 'The server returned an unexpected response.');
    }
  }

  AuthUser _parseUser(Map<String, dynamic> response) {
    try {
      return AuthUser.fromJson(response);
    } on FormatException {
      throw const ApiException(message: 'The server returned an unexpected response.');
    }
  }
}
