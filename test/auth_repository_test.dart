import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/features/auth/auth_repository.dart';
import 'package:paint_app/services/api_client.dart';
import 'package:paint_app/services/secure_token_storage.dart';

void main() {
  late _FakeApiClient apiClient;
  late _MemoryTokenStorage tokenStorage;
  late BackendAuthRepository repository;

  setUp(() {
    apiClient = _FakeApiClient();
    tokenStorage = _MemoryTokenStorage();
    repository = BackendAuthRepository(
      apiClient: apiClient,
      tokenStorage: tokenStorage,
    );
  });

  test('registration stores the JWT and returns user information', () async {
    apiClient.postResponse = _sessionJson;

    final user = await repository.register(
      email: 'user@example.com',
      password: 'password123',
    );

    expect(apiClient.lastPostPath, '/api/auth/register');
    expect(apiClient.lastPostBody, {
      'email': 'user@example.com',
      'password': 'password123',
    });
    expect(apiClient.lastPostAuthenticated, isFalse);
    expect(tokenStorage.accessToken, 'test-access-token');
    expect(tokenStorage.refreshToken, 'test-refresh-token');
    expect(user.email, 'user@example.com');
    expect(user.id, 'd5960c28-4aeb-48b0-b8bf-80d2bffaf4ac');
  });

  test('login stores the JWT returned by the backend', () async {
    apiClient.postResponse = _sessionJson;

    final user = await repository.login(
      email: 'user@example.com',
      password: 'password123',
    );

    expect(apiClient.lastPostPath, '/api/auth/login');
    expect(tokenStorage.accessToken, 'test-access-token');
    expect(tokenStorage.refreshToken, 'test-refresh-token');
    expect(user.email, 'user@example.com');
  });

  test(
    'invalid login credentials are reported without saving a token',
    () async {
      apiClient.postError = const ApiException(
        statusCode: 401,
        message: 'Unauthorized.',
      );

      await expectLater(
        repository.login(email: 'user@example.com', password: 'wrong-password'),
        throwsA(
          isA<ApiException>().having(
            (error) => error.statusCode,
            'status',
            401,
          ),
        ),
      );
      expect(tokenStorage.accessToken, isNull);
      expect(tokenStorage.refreshToken, isNull);
    },
  );

  test(
    'duplicate registration errors are propagated without storing a token',
    () async {
      apiClient.postError = const ApiException(
        statusCode: 409,
        message: 'Already registered.',
      );

      await expectLater(
        repository.register(email: 'user@example.com', password: 'password123'),
        throwsA(
          isA<ApiException>().having(
            (error) => error.statusCode,
            'status',
            409,
          ),
        ),
      );
      expect(tokenStorage.accessToken, isNull);
      expect(tokenStorage.refreshToken, isNull);
    },
  );

  test(
    'session restoration requests the current user with authentication',
    () async {
      tokenStorage.accessToken = 'saved-access-token';
      tokenStorage.refreshToken = 'saved-refresh-token';
      apiClient.getResponse = _userJson;

      final user = await repository.restoreSession();

      expect(apiClient.lastGetPath, '/api/user/me');
      expect(apiClient.lastGetAuthenticated, isTrue);
      expect(user?.email, 'user@example.com');
      expect(tokenStorage.accessToken, 'saved-access-token');
      expect(tokenStorage.refreshToken, 'saved-refresh-token');
    },
  );

  test(
    'restoring without a stored token does not make an API request',
    () async {
      expect(await repository.restoreSession(), isNull);
      expect(apiClient.lastGetPath, isNull);
    },
  );

  test('401 during restoration clears the expired token', () async {
    tokenStorage.accessToken = 'expired-access-token';
    tokenStorage.refreshToken = 'expired-refresh-token';
    apiClient.getError = const ApiException(
      statusCode: 401,
      message: 'Unauthorized.',
    );

    expect(await repository.restoreSession(), isNull);
    expect(tokenStorage.accessToken, isNull);
    expect(tokenStorage.refreshToken, isNull);
  });

  test('network failure during restoration keeps the saved token', () async {
    tokenStorage.accessToken = 'possibly-valid-access-token';
    tokenStorage.refreshToken = 'possibly-valid-refresh-token';
    apiClient.getError = const ApiException(
      message: 'Unavailable.',
      isNetworkFailure: true,
    );

    await expectLater(
      repository.restoreSession(),
      throwsA(
        isA<ApiException>().having(
          (error) => error.isNetworkFailure,
          'network failure',
          isTrue,
        ),
      ),
    );
    expect(tokenStorage.accessToken, 'possibly-valid-access-token');
    expect(tokenStorage.refreshToken, 'possibly-valid-refresh-token');
  });

  test(
    'logout revokes the refresh token and deletes both stored tokens',
    () async {
      tokenStorage.accessToken = 'saved-access-token';
      tokenStorage.refreshToken = 'saved-refresh-token';

      await repository.logout();

      expect(apiClient.lastPostPath, '/api/auth/logout');
      expect(apiClient.lastPostBody, {'refreshToken': 'saved-refresh-token'});
      expect(tokenStorage.accessToken, isNull);
      expect(tokenStorage.refreshToken, isNull);
    },
  );

  test(
    'logout still clears local tokens when backend revocation fails',
    () async {
      tokenStorage.accessToken = 'saved-access-token';
      tokenStorage.refreshToken = 'saved-refresh-token';
      apiClient.postError = const ApiException(
        message: 'Unavailable.',
        isNetworkFailure: true,
      );

      await expectLater(
        repository.logout(),
        throwsA(
          isA<ApiException>().having(
            (error) => error.isNetworkFailure,
            'network failure',
            isTrue,
          ),
        ),
      );
      expect(tokenStorage.accessToken, isNull);
      expect(tokenStorage.refreshToken, isNull);
    },
  );

  test(
    'session restoration works through a fresh repository instance',
    () async {
      tokenStorage.accessToken = 'persisted-access-token';
      tokenStorage.refreshToken = 'persisted-refresh-token';

      final restartedRepository = BackendAuthRepository(
        apiClient: apiClient,
        tokenStorage: tokenStorage,
      );
      final user = await restartedRepository.restoreSession();

      expect(user?.email, 'user@example.com');
      expect(apiClient.lastGetPath, '/api/user/me');
      expect(apiClient.lastGetAuthenticated, isTrue);
    },
  );
}

const _userJson = {
  'id': 'd5960c28-4aeb-48b0-b8bf-80d2bffaf4ac',
  'email': 'user@example.com',
  'createdAt': '2026-12-07T12:00:00Z',
};

const _sessionJson = {
  'token': 'test-access-token',
  'accessToken': 'test-access-token',
  'refreshToken': 'test-refresh-token',
  'expiresIn': 900,
  'accessTokenExpiresAt': '2026-12-07T12:15:00Z',
  'user': _userJson,
};

class _MemoryTokenStorage implements TokenStorage {
  String? accessToken;
  String? refreshToken;

  @override
  Future<String?> readAccessToken() async => accessToken;

  @override
  Future<String?> readRefreshToken() async => refreshToken;

  @override
  Future<void> writeTokens({
    required String accessToken,
    required String refreshToken,
  }) async {
    this.accessToken = accessToken;
    this.refreshToken = refreshToken;
  }

  @override
  Future<void> deleteTokens() async {
    accessToken = null;
    refreshToken = null;
  }
}

class _FakeApiClient implements ApiClient {
  Map<String, dynamic> getResponse = _userJson;
  List<Map<String, dynamic>> getListResponse = [];
  Map<String, dynamic> postResponse = _sessionJson;
  Map<String, dynamic> putResponse = {};
  Object? getError;
  Object? postError;
  String? lastGetPath;
  String? lastPostPath;
  Map<String, Object?>? lastPostBody;
  bool? lastGetAuthenticated;
  bool? lastPostAuthenticated;

  @override
  Future<Uint8List> getBytes(String path, {bool authenticated = false}) async =>
      Uint8List(0);

  @override
  Future<List<Map<String, dynamic>>> getListJson(
    String path, {
    bool authenticated = false,
  }) async => getListResponse;

  @override
  Future<Map<String, dynamic>> getJson(
    String path, {
    bool authenticated = false,
  }) async {
    lastGetPath = path;
    lastGetAuthenticated = authenticated;
    if (getError case final error?) throw error;
    return getResponse;
  }

  @override
  Future<Map<String, dynamic>> postJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async {
    lastPostPath = path;
    lastPostBody = body;
    lastPostAuthenticated = authenticated;
    if (postError case final error?) throw error;
    return postResponse;
  }

  @override
  Future<Map<String, dynamic>> postMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => postResponse;

  @override
  Future<Map<String, dynamic>> putJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async => putResponse;

  @override
  Future<Map<String, dynamic>> putMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => putResponse;

  @override
  Future<void> deleteJson(
    String path, {
    bool authenticated = false,
  }) async {}
}
